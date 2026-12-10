# Image du relais, pour un déploiement ultérieur (hébergeur UE). Inutile pour le MVP local.
# Construire d'abord sur le PC :  ./gradlew :server:installDist
# Puis :                          docker build -t relay server/
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY build/install/relay/ /app/
ENV RELAY_HOST=0.0.0.0 RELAY_PORT=8080 RELAY_DB=/data/relay.db
VOLUME /data
EXPOSE 8080
USER 1000
CMD ["/app/bin/relay"]
