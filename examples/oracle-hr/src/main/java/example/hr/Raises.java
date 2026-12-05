package example.hr;

import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.CallableStatementCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

// A raise for every employee, as Oracle's HRWebApp sample asks for one: a package function that returns a REF CURSOR
// of each employee's new salary, called as an anonymous block.
@Component
class Raises {

	// ojdbc's OracleTypes.CURSOR, named here since ojdbc is only on the run-time class path
	private static final int CURSOR = -10;

	private final JdbcTemplate jdbc;

	Raises(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	List<Object[]> by(int percent) {
		return jdbc.execute("begin ? := refcur_pkg.incrementsalary(?); end;",
				(CallableStatementCallback<List<Object[]>>) call -> {
					call.registerOutParameter(1, CURSOR);
					call.setInt(2, percent);
					call.execute();
					List<Object[]> raised = new ArrayList<>();
					try (ResultSet rows = (ResultSet) call.getObject(1)) {
						while (rows.next()) {
							raised.add(new Object[] { rows.getInt("employee_id"), rows.getBigDecimal("salary") });
						}
					}
					return raised;
				});
	}

}
