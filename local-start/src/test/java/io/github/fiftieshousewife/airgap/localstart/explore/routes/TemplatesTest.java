package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// An address a template writes is made plain, or passed over when only the rendered page knows it: Thymeleaf's links
// unwrapped, a JSP's context path dropped, an expression in a query left as an empty value.
class TemplatesTest {

    @Test
    void makesATemplatesAddressPlainOrPassesItOver() {
        assertAll(
                () -> assertThat(Templates.plain("@{/owners/new}")).isEqualTo("/owners/new"),
                () -> assertThat(Templates.plain("@{/owners(lastName=${name})}")).isEqualTo("/owners"),
                () -> assertThat(Templates.plain("${pageContext.request.contextPath}/item.action?id=${row.id}"))
                        .isEqualTo("/item.action?id="),
                () -> assertThat(Templates.plain("list.action")).isEqualTo("list.action"),
                () -> assertThat(Templates.plain("/vets.html?page=__${i}__")).isEqualTo("/vets.html?page="),
                () -> assertThat(Templates.plain("@{__${owner.id}__/edit}")).isNull(),
                () -> assertThat(Templates.plain("/owners/{ownerId}/pets/new")).isNull(),
                () -> assertThat(Templates.plain("@{")).isNull());
    }
}
