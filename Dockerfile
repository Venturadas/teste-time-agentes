# Contexto na raiz do projeto: o Maven copia ../frontend para dentro do JAR.

# Etapa 1: compila. Maven e código-fonte não vão para a imagem final.
FROM maven:3.9.16-eclipse-temurin-21 AS build
WORKDIR /projeto
COPY backend backend
COPY frontend frontend
# O cache do Maven evita baixar as dependências de novo a cada build.
# Os testes ficam no CI porque precisam de um PostgreSQL.
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -f backend/pom.xml package -DskipTests

# Etapa 2: só executa, com JRE e usuário sem privilégios.
FROM eclipse-temurin:21.0.13.1_2-jre-alpine
WORKDIR /app
RUN adduser -S -D -H -u 10001 cobrai
COPY --from=build /projeto/backend/target/cobrai.jar app.jar
USER 10001
EXPOSE 8080
# O prazo inicial cobre a subida do Spring e as migrations.
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -q -O /dev/null "http://127.0.0.1:${PORT:-8080}/actuator/health" || exit 1
# A memória do Java acompanha o limite do contêiner, com folga para o que fica fora do heap.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
