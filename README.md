# Erreur 42NFE: Authentication and/or authorization info expired

* Lancer la stack : 'docker compose up -d'
* Build du client : 'docker build . -t client-ldap-neo4j'
* Lancemetn du client : 'docker  run  --rm --name client-ldap-neo4j  -v "$(pwd)/logs":/logs client-ldap-neo4j'
