package edu.sv.ues.dam235.apirestdemo;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Disabled by default: loading the full context requires a reachable MariaDB
 * (Hibernate ddl-auto=update connects at startup) and the DB scripts in db/.
 * Remove @Disabled, or set DB_URL/DB_USER/DB_PASSWORD, to run it in an
 * environment where DBMediChart is available.
 */
@Disabled("Requires a running MariaDB on localhost:3306 with DBMediChart (db/script.sql, db/local-user.sql)")
@SpringBootTest
class ApirestdemoApplicationTests {

	@Test
	void contextLoads() {
	}
}
