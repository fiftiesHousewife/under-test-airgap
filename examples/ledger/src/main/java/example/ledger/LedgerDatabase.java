package example.ledger;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// The data source, its URL built here from the host, port and name the settings hold, as many older applications do.
@Configuration
class LedgerDatabase {

	@Bean
	DataSource dataSource(@Value("${ledger.database.host}") String host, @Value("${ledger.database.port}") int port,
			@Value("${ledger.database.name}") String name, @Value("${ledger.database.user}") String user) {
		return DataSourceBuilder.create().url("jdbc:postgresql://" + host + ":" + port + "/" + name).username(user)
			.build();
	}

}
