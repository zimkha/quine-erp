# Development only. The realm is copied, not mounted: Docker Desktop may not be
# allowed to read a mounted file. Rebuild and reset the container to reimport.
FROM quay.io/keycloak/keycloak:26.8.4
COPY quine-realm.dev.json /opt/keycloak/data/import/quine-realm.json
COPY quine-platform-realm.dev.json /opt/keycloak/data/import/quine-platform-realm.json
COPY themes/quine /opt/keycloak/themes/quine
