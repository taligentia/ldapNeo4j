# Neo4j Erreur 42NFE: Authentication and/or authorization info expired

* Lancer la stack :

	docker compose up -d
* Build du client : 

	docker build . -t client-ldap-neo4j
* Run du client :

	docker  run  --rm --name client-ldap-neo4j client-ldap-neo4j

# Origine du bug du driver Neo4j
Les erreurs 42NFE se produisent quand le bloc cypher est executé dans une session avec une trasaction automatique.
C'est le 3eme cas. La gestion de l'erreur est alors applicative avec un try/catch suivi de plusieurs retry.
