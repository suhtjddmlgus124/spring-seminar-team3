# OCI · kubectl 설정

와플스튜디오 클러스터의 `spring-seminar` 네임스페이스에 kubectl로 접속하기 위한 설정입니다.
kubectl은 명령을 실행할 때마다 OCI CLI로 인증 토큰을 받아 오므로, OCI를 먼저 설정한 뒤 kubectl을 설정합니다.

## OCI

1. 운영진이 세미나 등록 이메일로 Oracle Cloud 계정을 만들어 두었습니다. 활성화 메일(없으면 스팸함 확인)에서 비밀번호를 설정하고 https://cloud.oracle.com/?tenant=wafflestudio&domain=members 에 로그인합니다.
2. OCI CLI를 설치합니다. macOS는 `brew install oci-cli`, 그 외는 [설치 문서](https://docs.oracle.com/en-us/iaas/Content/API/SDKDocs/cliinstall.htm)를 따릅니다.
3. CLI가 내 계정으로 인증할 때 쓸 API 키를 만듭니다. 개인키는 이때만 받을 수 있으니 잃어버리지 않도록 하고, 다른 사람과 공유하지 않습니다.
   - 콘솔 프로필 → **My profile** → **Tokens and keys** → **Add API key** → **Generate API key pair** → **Download private key** → **Add**
4. 키와 config를 저장합니다. 화면의 **Configuration file preview**에 내 user OCID, fingerprint, tenancy, region이 들어 있으니 그대로 `~/.oci/config`에 붙여 넣고 `key_file`만 고칩니다.
   ```bash
   mkdir -p ~/.oci
   mv ~/Downloads/<받은 키>.pem ~/.oci/oci_api_key.pem
   chmod 600 ~/.oci/oci_api_key.pem
   vi ~/.oci/config   # key_file=~/.oci/oci_api_key.pem
   ```
5. 확인: 아래 명령이 `waffle-world`를 출력하면 됩니다. 실패하면 config의 값과 `key_file` 경로를 다시 확인합니다.
   ```bash
   oci ce cluster get --cluster-id ocid1.cluster.oc1.ap-chuncheon-1.aaaaaaaavihjioqxapksbnwkgqqervgbzweh4poaguhio7siicfc3fpsrexa --query data.name --raw-output
   ```

## kubectl

1. kubectl을 설치합니다. macOS는 `brew install kubectl`, 그 외는 [설치 문서](https://kubernetes.io/docs/tasks/tools/)를 따릅니다.
2. kubeconfig를 만들고 기본 네임스페이스를 지정합니다. 기존 `~/.kube/config`가 있으면 지우지 않고 새 context를 추가한 뒤 그 context로 전환합니다.
   ```bash
   oci ce cluster create-kubeconfig \
     --cluster-id ocid1.cluster.oc1.ap-chuncheon-1.aaaaaaaavihjioqxapksbnwkgqqervgbzweh4poaguhio7siicfc3fpsrexa \
     --file $HOME/.kube/config --region ap-chuncheon-1 \
     --token-version 2.0.0 --kube-endpoint PUBLIC_ENDPOINT
   kubectl config set-context --current --namespace=spring-seminar
   ```
3. 확인: `kubectl auth can-i create deployments`가 `yes`를 출력하면 됩니다.

> `~/.oci/config`에서 `[DEFAULT]`가 아닌 프로필(예: `[waffle]`)을 쓴다면, `oci` 명령에 `--profile waffle`을 붙이고 kubeconfig 생성 후 아래를 실행합니다. 이 설정이 없으면 kubectl이 `[DEFAULT]` 계정으로 토큰을 받아 `Unauthorized`가 납니다.
> ```bash
> kubectl config set-credentials user-cfc3fpsrexa --exec-env=OCI_CLI_PROFILE=waffle
> ```
