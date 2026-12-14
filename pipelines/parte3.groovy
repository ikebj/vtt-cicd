pipeline {
    agent any
    options { disableConcurrentBuilds() }
    triggers { pollSCM('* * * * *') }
    environment {
        APP_REPO = 'https://github.com/TU_USUARIO/virtualtabletop.git'
        INFRA_REPO = 'https://github.com/TU_USUARIO/vtt-cicd.git'
    }
    stages {
        stage('Clonar') {
            steps {
                git branch: 'main', url: env.INFRA_REPO
                dir('app') {
                    checkout scmGit(branches: [[name: '*/main']],
                        userRemoteConfigs: [[url: env.APP_REPO]],
                        extensions: [cloneOption(shallow: true, depth: 1, noTags: true)])
                }
                script {
                    env.TAG = sh(script: 'git -C app rev-parse --short HEAD', returnStdout: true).trim() + "-${env.BUILD_NUMBER}"
                }
            }
        }
        stage('Construir imagen') {
            steps { sh 'docker compose build' }
        }
        stage('Parar contenedores actuales') {
            steps { sh 'docker compose down' }
        }
        stage('Levantar y verificar') {
            steps {
                sh 'docker compose up -d'
                sh 'curl -fsS --retry 30 --retry-delay 2 --retry-all-errors -o /dev/null http://localhost:8272/'
            }
        }
        stage('Desplegar en Kubernetes') {
            steps {
                sh '''
                    kind get clusters | grep -qx vtt || kind create cluster --name vtt --config k8s/kind-cluster.yaml
                    kind export kubeconfig --name vtt
                    kind load docker-image vtt:$TAG --name vtt
                    sed "s/__TAG__/$TAG/" k8s/deployment.yaml | kubectl apply -f -
                    kubectl apply -f k8s/service.yaml
                    kubectl rollout status deployment/vtt-web --timeout=300s
                    curl -fsS --retry 30 --retry-delay 2 --retry-all-errors -o /dev/null http://localhost:30080/
                    kubectl get pods -o wide
                '''
            }
        }
    }
}
