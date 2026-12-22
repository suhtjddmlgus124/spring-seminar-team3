package com.wafflestudio.spring2026.waggle

import com.wafflestudio.spring2026.support.Week4ApiIntegrationTest
import com.wafflestudio.spring2026.support.runConcurrently
import com.wafflestudio.spring2026.waggle.dto.session.FieldPatch
import com.wafflestudio.spring2026.waggle.dto.session.RecordUpdateCommand
import com.wafflestudio.spring2026.waggle.model.Participation
import com.wafflestudio.spring2026.waggle.model.ParticipationAssignmentStatus
import com.wafflestudio.spring2026.waggle.model.ParticipationAttendanceStatus
import com.wafflestudio.spring2026.waggle.repository.EnrollmentRepository
import com.wafflestudio.spring2026.waggle.repository.ParticipationRepository
import com.wafflestudio.spring2026.waggle.repository.SessionRepository
import com.wafflestudio.spring2026.waggle.service.BatchUpdateRecordsParser
import com.wafflestudio.spring2026.waggle.service.EnrollmentNotFoundException
import com.wafflestudio.spring2026.waggle.service.EnrollmentService
import com.wafflestudio.spring2026.waggle.service.MyEnrollmentNotFoundException
import com.wafflestudio.spring2026.waggle.service.ParticipationService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.repository.findByIdOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class EnrollmentCancelAndRecordRollbackTest @Autowired constructor(
    private val enrollmentService: EnrollmentService,
    private val participationService: ParticipationService,
    private val batchUpdateRecordsParser: BatchUpdateRecordsParser,
    private val enrollmentRepository: EnrollmentRepository,
    private val participationRepository: ParticipationRepository,
    private val sessionRepository: SessionRepository,
) : Week4ApiIntegrationTest() {
    @Test
    fun `동시에 같은 수강 신청을 두 번 취소하면 1건만 성공하고 1건은 예외가 발생하며 출석 기록도 삭제된다`() {
        val seminarId = createSeminar()
        val sessionId = createSession(seminarId)
        val (rookie, enrollmentId) = enrolledRookie(seminarId)
        participationRepository.save(
            Participation(
                attendanceStatus = ParticipationAttendanceStatus.PRESENT,
                assignmentStatus = ParticipationAssignmentStatus.PASSED,
                enrollmentId = enrollmentId,
                sessionId = sessionId,
            ),
        )

        val cancelAt = now().toInstant()
        val results = runConcurrently(List(2) { rookie.id }) { rookieId ->
            runCatching { enrollmentService.cancelMyEnrollment(seminarId, rookieId, cancelAt) }
        }

        assertEquals(1, results.count { it.isSuccess }, results.toString())
        assertEquals(1, results.count { it.exceptionOrNull() is MyEnrollmentNotFoundException }, results.toString())
        assertNull(enrollmentRepository.findByIdOrNull(enrollmentId))
        assertNull(participationRepository.findByEnrollmentIdAndSessionId(enrollmentId, sessionId))
    }

    @Test
    fun `출석 및 과제 일괄 수정에 존재하지 않는 신청이 포함되면 앞선 기록도 저장되지 않는다`() {
        val seminarId = createSeminar()
        val sessionId = createSession(seminarId)
        val session = assertNotNull(sessionRepository.findByIdOrNull(sessionId))
        val enrollmentId = enrolledRookie(seminarId).enrollmentId

        val commands = listOf(
            RecordUpdateCommand(
                enrollmentId = enrollmentId,
                attendanceStatus = FieldPatch.Set(ParticipationAttendanceStatus.PRESENT),
                assignmentStatus = FieldPatch.Set(ParticipationAssignmentStatus.PASSED),
            ),
            RecordUpdateCommand(
                enrollmentId = MISSING_ID,
                attendanceStatus = FieldPatch.Set(ParticipationAttendanceStatus.ABSENT),
                assignmentStatus = FieldPatch.Omitted,
            ),
        )

        assertFailsWith<EnrollmentNotFoundException> {
            participationService.batchUpdateRecords(session, commands)
        }

        assertNull(participationRepository.findByEnrollmentIdAndSessionId(enrollmentId, sessionId))
    }

    @Test
    fun `출석과 과제 수정 시 생략은 기존 값을 유지하고 null 전달 시 초기화되며 둘 다 null이면 기록이 삭제된다`() {
        val seminarId = createSeminar()
        val sessionId = createSession(seminarId)
        val session = assertNotNull(sessionRepository.findByIdOrNull(sessionId))
        val enrollmentId = enrolledRookie(seminarId).enrollmentId

        // 1. 출석·과제 최초 등록
        participationService.batchUpdateRecords(
            session,
            listOf(
                RecordUpdateCommand(
                    enrollmentId = enrollmentId,
                    attendanceStatus = FieldPatch.Set(ParticipationAttendanceStatus.PRESENT),
                    assignmentStatus = FieldPatch.Set(ParticipationAssignmentStatus.PASSED),
                ),
            ),
        )

        val initial = assertNotNull(participationRepository.findByEnrollmentIdAndSessionId(enrollmentId, sessionId))
        assertEquals(ParticipationAttendanceStatus.PRESENT, initial.attendanceStatus)
        assertEquals(ParticipationAssignmentStatus.PASSED, initial.assignmentStatus)

        // 2. 출석은 null(초기화), 과제는 생략(유지)
        participationService.batchUpdateRecords(
            session,
            listOf(
                RecordUpdateCommand(
                    enrollmentId = enrollmentId,
                    attendanceStatus = FieldPatch.Clear,
                    assignmentStatus = FieldPatch.Omitted,
                ),
            ),
        )

        val afterPartialClear = assertNotNull(
            participationRepository.findByEnrollmentIdAndSessionId(enrollmentId, sessionId),
        )
        assertNull(afterPartialClear.attendanceStatus)
        assertEquals(ParticipationAssignmentStatus.PASSED, afterPartialClear.assignmentStatus)

        // 3. 남은 과제까지 null(초기화) -> 둘 다 null이므로 행 삭제
        participationService.batchUpdateRecords(
            session,
            listOf(
                RecordUpdateCommand(
                    enrollmentId = enrollmentId,
                    attendanceStatus = FieldPatch.Omitted,
                    assignmentStatus = FieldPatch.Clear,
                ),
            ),
        )

        val afterFullClear = participationRepository.findByEnrollmentIdAndSessionId(enrollmentId, sessionId)
        assertNull(afterFullClear)
    }

    @Test
    fun `파서는 필드 생략과 null 전달을 정확히 구분한다`() {
        val json = objectMapper.readTree(
            """
            {
              "records": [
                {
                  "enrollmentId": 1,
                  "attendanceStatus": "PRESENT"
                },
                {
                  "enrollmentId": 2,
                  "attendanceStatus": null,
                  "assignmentStatus": "NOT_SUBMITTED"
                }
              ]
            }
            """.trimIndent()
        )

        val commands = batchUpdateRecordsParser.parse(json)

        assertEquals(2, commands.size)
        assertEquals(FieldPatch.Set(ParticipationAttendanceStatus.PRESENT), commands[0].attendanceStatus)
        assertEquals(FieldPatch.Omitted, commands[0].assignmentStatus)

        assertEquals(FieldPatch.Clear, commands[1].attendanceStatus)
        assertEquals(FieldPatch.Set(ParticipationAssignmentStatus.NOT_SUBMITTED), commands[1].assignmentStatus)
    }
}
