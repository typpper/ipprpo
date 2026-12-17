pipeline {
    agent any

    parameters {
        choice(
            name: 'APP_ENV',
            choices: ['dev', 'test'],
            description: 'Выбор окружения конфигурации для проверки приложения'
        )
    }

    stages {
        stage('Build') {
            steps {
                echo "Этап Build: env=${params.APP_ENV}"
                bat 'mvn clean compile'
            }
        }
        stage('Static Analysis') {
            steps {
                echo 'Этап Static Analysis: Checkstyle'
                bat 'mvn checkstyle:check'
            }
        }
        stage('Test') {
            steps {
                echo 'Этап Test: JUnit'
                bat 'mvn test'
            }
        }
        stage('Package') {
            steps {
                echo 'Этап Package: сборка JAR'
                bat 'mvn package -DskipTests'
            }
        }
        stage('Verify Config and Secret') {
            steps {
                script {
                    if (!params.APP_ENV in ['dev', 'test']) {
                        error("Неподдерживаемое окружение: ${params.APP_ENV}")
                    }
                }
                withCredentials([string(credentialsId: 'bicycle-rental-secret-token',
                        variable: 'APP_SECRET_TOKEN')]) {
                    bat "mvn exec:java -Dexec.mainClass=by.ipprpo.rental.config.ConfigCheckRunner -Dapp.config=config/${params.APP_ENV}.properties"
                }
            }
        }
    }

    post {
        success {
            echo "Pipeline завершён успешно: SUCCESS (env=${params.APP_ENV})"
        }
        failure {
            echo "Pipeline упал: FAILURE (env=${params.APP_ENV})"
        }
    }
}