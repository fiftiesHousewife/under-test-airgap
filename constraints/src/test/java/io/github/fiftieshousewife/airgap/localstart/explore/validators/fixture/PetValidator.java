package io.github.fiftieshousewife.airgap.localstart.explore.validators.fixture;

// A validator in Spring's style: each check compares a getter's value in the method itself, and rejects the field by
// its name
public final class PetValidator {

    private static final int LONGEST_NAME = 30;
    private static final int OLDEST = 40;

    public void validate(final Pet pet, final Errors errors) {
        final String name = pet.getName();
        if (name == null || name.isEmpty()) {
            errors.rejectValue("name", "required");
        } else if (name.length() > LONGEST_NAME) {
            errors.rejectValue("name", "tooLong");
        }
        validateAge(pet, errors);
    }

    private static void validateAge(final Pet pet, final Errors errors) {
        if (pet.getAge() != null && pet.getAge() > OLDEST) {
            errors.rejectValue("age", "tooOld");
        }
    }
}
