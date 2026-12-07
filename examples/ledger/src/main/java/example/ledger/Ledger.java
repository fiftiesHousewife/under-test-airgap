package example.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.CallableStatementCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

// The accounts and their entries, in plain SQL, and an account's balance from the database's function
// account_balance.
@Component
class Ledger {

	private final JdbcTemplate jdbc;

	Ledger(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	List<Map<String, Object>> accounts() {
		return jdbc.queryForList("SELECT id, name FROM accounts ORDER BY name");
	}

	List<Map<String, Object>> entries(int account) {
		return jdbc.queryForList(
				"SELECT amount, booked_on FROM entries WHERE account_id = ? ORDER BY booked_on, id", account);
	}

	void book(int account, BigDecimal amount, LocalDate on) {
		jdbc.update("INSERT INTO entries (account_id, amount, booked_on) VALUES (?, ?, ?)", account, amount, on);
	}

	BigDecimal balance(int account) {
		return jdbc.execute("{call account_balance(?)}", (CallableStatementCallback<BigDecimal>) call -> {
			call.setInt(1, account);
			call.execute();
			try (var rows = call.getResultSet()) {
				return rows.next() ? rows.getBigDecimal("balance") : BigDecimal.ZERO;
			}
		});
	}

}
