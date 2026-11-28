# syntax=docker/dockerfile:1

# -----------------------------------------------------------------------------
# Etapa 1: build do JAR executável do servidor MCP.
# -----------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /workspace

# Copia primeiro os POMs para aproveitar o cache de dependências.
COPY pom.xml .
COPY servidor/pom.xml servidor/pom.xml
COPY cliente-demo/pom.xml cliente-demo/pom.xml
RUN mvn -B -pl servidor -am dependency:go-offline

# Copia apenas o necessário para o servidor.
COPY servidor/src servidor/src
RUN mvn -B -pl servidor -am package -DskipTests

# -----------------------------------------------------------------------------
# Etapa 2: imagem mínima de execução.
# -----------------------------------------------------------------------------
FROM eclipse-temurin:21-jre

WORKDIR /app
COPY --from=build /workspace/servidor/target/servidor-all.jar /app/servidor.jar

# Usuário sem privilégios; o processo só precisa ler o JAR e usar stdin/stdout.
USER 10001:10001

# stdout é exclusivo do JSON-RPC. Logs vão para stderr.
ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-jar", "/app/servidor.jar"]
