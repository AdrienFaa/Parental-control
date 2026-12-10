# Image du relais (déployée chez Scaleway par le workflow « Serveur Scaleway »). Inutile en local.
# Construire d'abord sur le PC :  ./gradlew :server:installDist
# Puis :                          docker build -t relay server/
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --chown=1000:1000 build/install/relay/ /app/
ENV RELAY_HOST=0.0.0.0 RELAY_PORT=8080 RELAY_DB=/data/relay.db JAVA_OPTS="-Xmx256m"
RUN mkdir -p /data && chown 1000:1000 /data
VOLUME /data
EXPOSE 8080
USER 1000
CMD ["/app/bin/relay"]
