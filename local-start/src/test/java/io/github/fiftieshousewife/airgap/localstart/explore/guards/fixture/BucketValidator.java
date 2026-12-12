package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

// Checks that compare a column with a value: a constant of an enum, kept by name or by position, and a value given
public final class BucketValidator {

    private BucketValidator() {
    }

    public static void validateWorking(final Bucket bucket) {
        if (!BucketType.WORKING.equals(bucket.getType())) {
            throw new MemberNotActiveException();
        }
    }

    public static void validateRank(final Bucket bucket) {
        if (bucket.getRank() != BucketType.WORKING) {
            throw new MemberNotActiveException();
        }
    }

    public static void validateNotLoan(final Bucket bucket) {
        if (BucketType.LOAN.equals(bucket.getType())) {
            throw new MemberNotActiveException();
        }
    }

    public static void validateFound(final Bucket bucket) {
        if (bucket != null && !BucketType.WORKING.equals(bucket.getType())) {
            final String expected = BucketType.WORKING.name();
            throw new MemberNotActiveException(expected);
        }
    }

    public static void validateWoven(final WovenBucket bucket) {
        if (!BucketType.WORKING.equals(bucket.getType())) {
            throw new MemberNotActiveException();
        }
    }
}
