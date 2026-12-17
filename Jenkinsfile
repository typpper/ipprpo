pipeline {
    agent any

    parameters {
        choice(
            name: 'APP_ENV',
            choices: ['dev', 'test'],
            description: 'Окружение для проверки конфигурации, развёртывания и запуска'
        )
    }

    environment {
        DEPLOY_DIR = 'C:\\JenkinsDeploy\\BicycleRental'
        JAR_NAME = 'bicycle-rental.jar'
    }

    stages {
        stage('Build') {
            steps {
                echo "Build: env=${params.APP_ENV}"
                bat 'mvn clean compile'
            }
        }
        stage('Static Analysis') {
            steps {
                bat 'mvn checkstyle:check'
            }
        }
        stage('Test') {
            steps {
                bat 'mvn test'
            }
        }
        stage('Verify Config and Secret') {
            steps {
                withCredentials([string(
                        credentialsId: 'bicycle-rental-secret-token',
                        variable: 'APP_SECRET_TOKEN')]) {
                    bat "mvn exec:java \"-Dexec.mainClass=by.ipprpo.rental.config.ConfigCheckRunner\" \"-Dapp.config=config/${params.APP_ENV}.properties\""
                }
            }
        }
        stage('Package') {
            steps {
                bat 'mvn package -DskipTests'
            }
        }
        stage('Verify JAR') {
            steps {
                bat '''
                    if not exist "target\\%JAR_NAME%" (
                        echo ERROR: JAR not found
                        exit /b 1
                    )
                    dir "target\\%JAR_NAME%"
                '''
            }
        }
        stage('Backup') {
            steps {
                bat '''
                    if not exist "%DEPLOY_DIR%" mkdir "%DEPLOY_DIR%"
                    if not exist "%DEPLOY_DIR%\\backup" mkdir "%DEPLOY_DIR%\\backup"
                    if exist "%DEPLOY_DIR%\\application.jar" (
                        copy /Y "%DEPLOY_DIR%\\application.jar" "%DEPLOY_DIR%\\backup\\previous-application.jar"
                        echo BACKUP_CREATED
                    ) else (
                        echo NO_PREVIOUS_JAR_TO_BACKUP
                    )
                '''
            }
        }
        stage('Deploy') {
            steps {
                bat '''
                    if not exist "target\\%JAR_NAME%" exit /b 1
                    if not exist "config\\dev.properties" exit /b 1
                    if not exist "config\\test.properties" exit /b 1
                    if not exist "%DEPLOY_DIR%" mkdir "%DEPLOY_DIR%"
                    if not exist "%DEPLOY_DIR%\\config" mkdir "%DEPLOY_DIR%\\config"
                    if not exist "%DEPLOY_DIR%\\backup" mkdir "%DEPLOY_DIR%\\backup"
                    copy /Y "target\\%JAR_NAME%" "%DEPLOY_DIR%\\application.jar"
                    copy /Y "config\\dev.properties" "%DEPLOY_DIR%\\config\\dev.properties"
                    copy /Y "config\\test.properties" "%DEPLOY_DIR%\\config\\test.properties"
                    if not exist "%DEPLOY_DIR%\\application.jar" exit /b 1
                    if not exist "%DEPLOY_DIR%\\config\\%APP_ENV%.properties" exit /b 1
                    echo DEPLOY_FILES_OK
                    dir "%DEPLOY_DIR%"
                    dir "%DEPLOY_DIR%\\config"
                '''
            }
        }
        stage('Run and Verify') {
            steps {
                script {
                    try {
                        bat 'java -version'
                        withCredentials([string(
                                credentialsId: 'bicycle-rental-secret-token',
                                variable: 'APP_SECRET_TOKEN')]) {
                            bat '''
                                java -Dapp.config="%DEPLOY_DIR%\\config\\%APP_ENV%.properties" -jar "%DEPLOY_DIR%\\application.jar" > verify.log 2>&1
                                if errorlevel 1 (
                                    type verify.log
                                    exit /b 1
                                )
                                type verify.log
                                findstr /C:"DEPLOY_ENV=%APP_ENV%" verify.log >nul || exit /b 1
                                findstr /C:"SMOKE_TEST_SUCCESS" verify.log >nul || exit /b 1
                                echo VERIFY_SUCCESS
                            '''
                        }
                    } catch (Exception e) {
                        echo 'Run and Verify failed, attempting rollback...'
                        bat '''
                            if exist "%DEPLOY_DIR%\\backup\\previous-application.jar" (
                                copy /Y "%DEPLOY_DIR%\\backup\\previous-application.jar" "%DEPLOY_DIR%\\application.jar"
                                echo ROLLBACK_COMPLETED
                            ) else (
                                echo ROLLBACK_SKIPPED_NO_BACKUP
                            )
                        '''
                        error("Run and Verify failed: ${e.message}")
                    }
                }
            }
        }
    }

    post {
        success {
            echo "Deployment pipeline SUCCESS (env=${params.APP_ENV})"
        }
        failure {
            echo "Deployment pipeline FAILURE (env=${params.APP_ENV})"
        }
    }
}