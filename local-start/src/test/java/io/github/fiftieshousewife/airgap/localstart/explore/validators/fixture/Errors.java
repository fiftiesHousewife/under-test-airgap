package io.github.fiftieshousewife.airgap.localstart.explore.validators.fixture;

// The errors a validator rejects a field with, as Spring's Errors takes them: the field's name and a code
public interface Errors {

    void rejectValue(String field, String code);
}
