package test;

import java.io.FileWriter;
import java.io.InputStream;
import java.io.PrintWriter;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Config;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Session;
import org.neo4j.driver.exceptions.AuthorizationExpiredException;
import org.neo4j.driver.exceptions.Neo4jException;

import test.Statements.Statement;

/**
 * Client de test reproduisant le chemin de l'application : même Config driver,
 * auth basic, executeWrite, détection 42NFE (causes + suppressed) et nouveaux
 * essais applicatifs avec pause.
 */
public class AuthExpiredClient {

	private static final DateTimeFormatter HMS = DateTimeFormatter.ofPattern("HH:mm:ss");

	private static String env(String name, String def) {
		String v = System.getenv(name);
		return v == null || v.isBlank() ? def : v;
	}

	private static void mark(String msg) {
		System.out.println("### " + LocalTime.now().format(HMS) + " " + msg);
		System.out.flush();
	}

	private static void info(String msg) {
		System.out.println("    " + LocalTime.now().format(HMS) + " " + msg);
		System.out.flush();
	}

	// ---------------------------------------------------------------- versions

	private static String mavenVersion(String groupId, String artifactId) {
		String path = "/META-INF/maven/" + groupId + "/" + artifactId + "/pom.properties";
		try (InputStream in = AuthExpiredClient.class.getResourceAsStream(path)) {
			if (in == null)
				return null;
			Properties p = new Properties();
			p.load(in);
			return p.getProperty("version");
		} catch (Exception e) {
			return null;
		}
	}

	static void printVersions() {
		System.out.println("neo4j-java-driver : " + mavenVersion("org.neo4j.driver", "neo4j-java-driver"));
		for (String a : new String[] { "neo4j-bolt-connection", "neo4j-bolt-connection-netty",
				"neo4j-bolt-connection-pooled", "neo4j-bolt-connection-routed" }) {
			String v = mavenVersion("org.neo4j.bolt", a);
			if (v != null)
				System.out.println(a + " : " + v);
		}
		System.out.println("java.version : " + System.getProperty("java.version"));
	}

	// ------------------------------------------- même code que l'application

	static Driver getBuilder(String uri, String user, String password, long maxTxRetrySeconds) {
		Config config = Config.builder().withMaxConnectionPoolSize(100).withMaxConnectionLifetime(9, TimeUnit.MINUTES)
				.withMaxTransactionRetryTime(maxTxRetrySeconds, TimeUnit.SECONDS).build();
		return GraphDatabase.driver(uri, AuthTokens.basic(user, password), config);
	}

	static boolean isAuthExpired(Throwable t) {
		return isAuthExpired(t, Collections.newSetFromMap(new IdentityHashMap<>()));
	}

	private static boolean isAuthExpired(Throwable t, Set<Throwable> vus) {
		if (t == null || !vus.add(t))
			return false;
		if (t instanceof AuthorizationExpiredException)
			return true;
		if (t instanceof Neo4jException ne && ("42NFE".equals(ne.gqlStatus())
				|| "Neo.ClientError.Security.AuthorizationExpired".equals(ne.code())))
			return true;
		for (Throwable s : t.getSuppressed())
			if (isAuthExpired(s, vus))
				return true;
		return isAuthExpired(t.getCause(), vus);
	}

	static void doSendCypher(Statement statement, Driver driver, int i) {
		try (Session session = driver.session()) {
			session.executeWrite(tx -> {
				tx.run(statement.getStatement(), statement.getParameters()).consume();
				return null;
			});
		}
	}

	static void sendCypher(Statement statement, Driver driver, int i, long[] delaysMs, PrintWriter traces)
			throws InterruptedException {
		for (int attempt = 0;; attempt++) {
			try {
				doSendCypher(statement, driver, i);
				if (attempt > 0)
					mark(">>> rétabli après " + attempt + " nouvel(s) essai(s) applicatif(s)");
				return;
			} catch (Neo4jException e) {
				traces.println("==== " + LocalTime.now().format(HMS) + " essai " + i + " tentative " + attempt);
				e.printStackTrace(traces);
				traces.flush();
				if (!isAuthExpired(e)) {
					mark(">>> ERREUR non liée à 42NFE : " + e.getClass().getSimpleName() + " : " + e.getMessage());
					throw e;
				}
				if (attempt >= delaysMs.length) {
					mark(">>> 42NFE : abandon après " + attempt + " nouveaux essais (" + e.getClass().getSimpleName()
							+ ")");
					throw e;
				}
				mark(">>> 42NFE détecté (" + e.getClass().getSimpleName() + "), nouvel essai " + (attempt + 1) + "/"
						+ delaysMs.length + " dans " + delaysMs[attempt] + " ms");
				Thread.sleep(delaysMs[attempt]);
			}
		}
	}

	static void doReadCypherByTransaction(Statement statement, Driver driver, int i) {
		try (Session session = driver.session()) {
			session.executeRead(tx -> {
				org.neo4j.driver.Result result = tx.run(statement.getStatement(), statement.getParameters());
				int nb = 0;
				while (result.hasNext()) {
					nb++;
					result.next();
				}
				return null;
			});
		}
	}

	static void readCypherByTransaction(Statement statement, Driver driver, int i, long[] delaysMs, PrintWriter traces)
			throws InterruptedException {
		for (int attempt = 0;; attempt++) {
			try {
				doReadCypherByTransaction(statement, driver, i);
				if (attempt > 0)
					mark(">>> rétabli après " + attempt + " nouvel(s) essai(s) applicatif(s)");
				return;
			} catch (Neo4jException e) {
				traces.println("==== " + LocalTime.now().format(HMS) + " essai " + i + " tentative " + attempt);
				e.printStackTrace(traces);
				traces.flush();
				if (!isAuthExpired(e)) {
					mark(">>> ERREUR non liée à 42NFE : " + e.getClass().getSimpleName() + " : " + e.getMessage());
					throw e;
				}
				if (attempt >= delaysMs.length) {
					mark(">>> 42NFE : abandon après " + attempt + " nouveaux essais (" + e.getClass().getSimpleName()
							+ ")");
					throw e;
				}
				mark(">>> 42NFE détecté (" + e.getClass().getSimpleName() + "), nouvel essai " + (attempt + 1) + "/"
						+ delaysMs.length + " dans " + delaysMs[attempt] + " ms");
				Thread.sleep(delaysMs[attempt]);
			}
		}
	}

	static void doReadCypherBySession(Statement statement, Driver driver, int i) {
		try (Session session = driver.session()) {
			org.neo4j.driver.Result result = session.run(statement.getStatement(), statement.getParameters());
			int nb = 0;
			while (result.hasNext()) {
				nb++;
				result.next();
			}
		}
	}

	static void readCypherBySession(Statement statement, Driver driver, int i, long[] delaysMs, PrintWriter traces)
			throws InterruptedException {
		for (int attempt = 0;; attempt++) {
			try {
				doReadCypherBySession(statement, driver, i);
				if (attempt > 0)
					mark(">>> rétabli après " + attempt + " nouvel(s) essai(s) applicatif(s)");
				return;
			} catch (Neo4jException e) {
				traces.println("==== " + LocalTime.now().format(HMS) + " essai " + i + " tentative " + attempt);
				e.printStackTrace(traces);
				traces.flush();
				if (!isAuthExpired(e)) {
					mark(">>> ERREUR non liée à 42NFE : " + e.getClass().getSimpleName() + " : " + e.getMessage());
					throw e;
				}
				if (attempt >= delaysMs.length) {
					mark(">>> 42NFE : abandon après " + attempt + " nouveaux essais (" + e.getClass().getSimpleName()
							+ ")");
					throw e;
				}
				mark(">>> 42NFE détecté (" + e.getClass().getSimpleName() + "), nouvel essai " + (attempt + 1) + "/"
						+ delaysMs.length + " dans " + delaysMs[attempt] + " ms");
				Thread.sleep(delaysMs[attempt]);
			}
		}
	}

	// ------------------------------------------------------------------ main

	public static void main(String[] args) throws Exception {
		if (args.length > 0 && args[0].equals("--version")) {
			printVersions();
			return;
		}

		String uri = env("NEO4J_URI", "bolt://172.17.0.1:7687");
		String user = env("NEO4J_USER", "client");
		String password = env("NEO4J_PASSWORD", "password");
		String logs = env("LOGS", "/logs");
		long interval = Long.parseLong(env("INTERVAL", "1"));
		int count = Integer.parseInt(env("COUNT", "30"));
		long maxTxRetry = Long.parseLong(env("MAX_TX_RETRY_SECONDS", "30"));
		String[] d = env("RETRY_DELAYS_MS", "500,1000,5000").split(",");
		long[] delaysMs = new long[d.length];
		for (int k = 0; k < d.length; k++)
			delaysMs[k] = Long.parseLong(d[k].trim());

		printVersions();
		mark("connexion " + user + "@" + uri + " (intervalle " + interval + "s, " + count + " essais, retry driver "
				+ maxTxRetry + "s), logs " + logs);
		int ok = 0, ko = 0;
		try (Driver driver = getBuilder(uri, user, password, maxTxRetry);) {
			PrintWriter traces = new PrintWriter(System.err);
			driver.verifyConnectivity();
			Statement statement;
			mark("Clean all");
			statement = new Statements()
					.add("call apoc.periodic.iterate(" + "		\"MATCH (n:Test) return n\", \"DETACH DELETE n\", "
							+ "		{ batchSize:1000 } )" + " yield batches, total return batches, total")
					.getStatements().get(0);
			sendCypher(statement, driver, ko, delaysMs, traces);
			for (int j = 0; j < 20; j++) {
				statement = new Statements()
						.add("MERGE (n:Test {id: $j}) SET n.ts = timestamp(), n.j = $j RETURN n.ts", Map.of("j", j))
						.getStatements().get(0);
				sendCypher(statement, driver, ko, delaysMs, traces);
			}
			mark("ByTransaction");
			for (int i = 1; i <= count; i++) {
				long t0 = System.currentTimeMillis();
				try {
					statement = new Statements().add("MATCH (n:Test )  ORDER BY n.id RETURN n LIMIT 250", true)
							.getStatements().get(0);
					readCypherByTransaction(statement, driver, i, delaysMs, traces);
					ok++;
					long ms = System.currentTimeMillis() - t0;
					if (ms > 2000)
						mark(">>> essai " + i + " OK mais lent : " + ms + " ms (retries internes du driver)");
					else
						info("essai " + i + " OK (" + ms + " ms)");
				} catch (Neo4jException e) {
					ko++;
					info("essai " + i + " KO après " + (System.currentTimeMillis() - t0) + " ms");
				}
				Thread.sleep(interval * 1000);
			}
			mark("BySession");
			for (int i = 1; i <= count; i++) {
				long t0 = System.currentTimeMillis();
				try {
					statement = new Statements().add("MATCH (n:Test )  ORDER BY n.id RETURN n LIMIT 250", true)
							.getStatements().get(0);
					readCypherBySession(statement, driver, i, delaysMs, traces);
					ok++;
					long ms = System.currentTimeMillis() - t0;
					if (ms > 2000)
						mark(">>> essai " + i + " OK mais lent : " + ms + " ms (retries internes du driver)");
					else
						info("essai " + i + " OK (" + ms + " ms)");
				} catch (Neo4jException e) {
					ko++;
					info("essai " + i + " KO après " + (System.currentTimeMillis() - t0) + " ms");
				}
				Thread.sleep(interval * 1000);
			}
			mark("Clean all");
			statement = new Statements()
					.add("call apoc.periodic.iterate(" + "		\"MATCH (n:Test) return n\", \"DETACH DELETE n\", "
							+ "		{ batchSize:1000 } )" + " yield batches, total return batches, total")
					.getStatements().get(0);
			sendCypher(statement, driver, ko, delaysMs, traces);
		}
		mark("fin : " + ok + " OK, " + ko + " KO");
	}
}
