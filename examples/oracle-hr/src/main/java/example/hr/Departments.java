package example.hr;

import org.springframework.data.jpa.repository.JpaRepository;

interface Departments extends JpaRepository<Department, Integer> {
}
