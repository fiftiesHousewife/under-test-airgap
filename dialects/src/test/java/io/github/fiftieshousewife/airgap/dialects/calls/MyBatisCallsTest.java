package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

// MyBatis's CALLABLE statements are answered by the stand-in's stubs as on the real database: a procedure's rows read
// as its call's results, mapped by resultType, and rows a case gives into an out parameter registered with
// jdbcType=CURSOR read as a ResultSet and mapped by a result map into the parameter map.
class MyBatisCallsTest {

    private static final String STUBS = String.join("\n", "procedure\thr.emp_pkg.list_jobs",
            "parameter\tdepartment_id\tin", "parameter\tjobs\tout", "case", "when\tdepartment_id\t60",
            "rows\tjob_id\tvarchar(10)\tsalary\tinteger", "into\tjobs", "row\tIT_PROG\t9000", "row\tIT_QA\t7000",
            "procedure\thr.emp_pkg.departments", "case", "rows\tdepartment_id\tinteger\tname\tvarchar(20)",
            "row\t60\tIT", "row\t90\tExecutive");

    private static final String MAPPER = String.join("\n", "<?xml version=\"1.0\" encoding=\"UTF-8\"?>",
            "<!DOCTYPE mapper PUBLIC \"-//mybatis.org//DTD Mapper 3.0//EN\""
                    + " \"http://mybatis.org/dtd/mybatis-3-mapper.dtd\">",
            "<mapper namespace=\"hr\">",
            "  <resultMap id=\"job\" type=\"java.util.HashMap\">",
            "    <result column=\"job_id\" property=\"job\"/><result column=\"salary\" property=\"salary\"/>",
            "  </resultMap>",
            "  <select id=\"listJobs\" statementType=\"CALLABLE\" parameterType=\"map\">",
            "    {call hr.emp_pkg.list_jobs(#{department, mode=IN, jdbcType=INTEGER},",
            "      #{jobs, mode=OUT, jdbcType=CURSOR, javaType=java.sql.ResultSet, resultMap=job})}",
            "  </select>",
            "  <select id=\"departments\" statementType=\"CALLABLE\" resultType=\"java.util.HashMap\">",
            "    {call hr.emp_pkg.departments()}",
            "  </select>",
            "</mapper>");

    private static SqlSession session(final Connection standIn) {
        final Configuration configuration = new Configuration(new Environment("stand-in",
                new JdbcTransactionFactory(), new SingleConnectionDataSource(standIn, true)));
        new XMLMapperBuilder(new ByteArrayInputStream(MAPPER.getBytes(StandardCharsets.UTF_8)), configuration,
                "hr.xml", configuration.getSqlFragments()).parse();
        return new SqlSessionFactoryBuilder().build(configuration).openSession();
    }

    private static Connection standIn(final Path folder) throws Exception {
        final Path stubs = Files.write(folder.resolve("stubs.txt"), STUBS.getBytes(StandardCharsets.UTF_8));
        return (Connection) new H2StandIns(MyBatisCallsTest.class.getClassLoader(),
                Dialect.named("oracle", null).withStubs(stubs.toFile())).connect("mybatis", new Properties());
    }

    @Test
    void mapsACursorOutParameterAndAProceduresRows(@TempDir final Path folder) throws Exception {
        final Map<String, Object> parameters = new HashMap<>();
        parameters.put("department", 60);
        final List<Map<String, Object>> departments;
        try (Connection standIn = standIn(folder); SqlSession session = session(standIn)) {
            session.selectList("hr.listJobs", parameters);
            departments = session.selectList("hr.departments");
        }
        assertAll(
                () -> assertThat((List<?>) parameters.get("jobs")).hasSize(2).first().asString()
                        .contains("job=IT_PROG", "salary=9000"),
                () -> assertThat(departments).hasSize(2).last().asString().contains("Executive"));
    }
}
