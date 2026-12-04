package example.hr;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface Employees extends JpaRepository<Employee, Integer> {

	Page<Employee> findByDepartmentId(Integer departmentId, Pageable page);

	@Query("select e from Employee e where upper(e.lastName) like upper(concat(:name, '%')) order by e.lastName")
	List<Employee> findByLastNameStarting(@Param("name") String name);

	// Oracle's own SQL, as an old application's report writes it: NVL and DECODE over a department's employees
	@Query(value = "SELECT d.department_name, COUNT(e.employee_id), NVL(SUM(e.salary), 0),"
			+ " DECODE(COUNT(e.commission_pct), 0, 'none', 'some') FROM departments d"
			+ " LEFT JOIN employees e ON e.department_id = d.department_id"
			+ " GROUP BY d.department_name ORDER BY d.department_name", nativeQuery = true)
	List<Object[]> salariesByDepartment();

}
