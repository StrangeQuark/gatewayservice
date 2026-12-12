pipeline {
    agent { label 'linux-agent' }

        environment {
            VAULT_URL = credentials('VAULT_URL')
            CICD_TOKEN = credentials('GATEWAY_CICD_TOKEN')
            VAULTSERVICE_ENABLED = credentials('VAULTSERVICE_ENABLED')
            KUBERNETES_CICD_TOKEN = credentials('KUBERNETES_CICD_TOKEN')
        }

    stages {
        stage("Retrieve Env Vars") {
            steps {
                script {
                    if(VAULTSERVICE_ENABLED == "true") {
                        def response = httpRequest(
                            url: VAULT_URL + '/api/vault/cicd',
                            httpMode: 'POST',
                            contentType: 'APPLICATION_JSON',
                            requestBody: '{"serviceName":"gatewayservice","environmentName":"e3"}',
                            customHeaders: [
                                [name: 'X-CICD-TOKEN', value: CICD_TOKEN, maskValue: true]
                            ],
                            validResponseCodes: '200'
                        )

                        writeFile file: 'gatewayservice.env', text: response.content
                        echo "Environment variables written to gatewayservice.env"
                    }
                }
            }
        }
        stage("Test") {
            steps {
                sh "./mvnw clean test"
            }
        }

        stage("Deploy & Health Check") {
            steps {
                script {
                    def kubernetesEnabled = env.KUBERNETES_ENABLED == "true"

                    if(kubernetesEnabled) {
                        def imageRepository = env.SERVICE_IMAGE_REPOSITORY
                        def kubernetesServiceUrl = env.KUBERNETESERVICE_URL

                        if(imageRepository.isEmpty() || kubernetesServiceUrl.isEmpty())
                            error("GatewayService Kubernetes deployment configuration is incomplete")

                        def image = imageRepository + ":" + env.BUILD_NUMBER

                        withEnv(["SERVICE_IMAGE=" + image, "KUBERNETESERVICE_URL=" + kubernetesServiceUrl]) {
                            sh "docker build -t " + image + " ."
                            sh "docker push " + image
                            sh '''
                                curl --fail-with-body -X POST \\
                                    -H "X-CICD-TOKEN: $KUBERNETES_CICD_TOKEN" \\
                                    -F "serviceName=gatewayservice" \\
                                    -F "image=$SERVICE_IMAGE" \\
                                    -F "environmentFile=@gatewayservice.env" \\
                                    "$KUBERNETESERVICE_URL/api/kubernetes/deploy"
                            '''
                        }
                        return
                    }

                    try {
                        sh "docker compose --env-file gatewayservice.env up --build -d --wait --wait-timeout 600"
                        echo "All containers are up and healthy."
                    } catch (ex) {
                        echo "Unexpected failure: ${ex.getMessage()}"
                        sh(returnStatus: true, script: "docker compose --env-file gatewayservice.env down")
                        throw ex
                    }
                }
            }
        }
    }
    post {
        always {
            sh "rm -f gatewayservice.env"
            echo "Cleaned up gatewayservice.env"
        }
    }
}
