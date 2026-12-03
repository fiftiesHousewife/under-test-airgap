# Where this example comes from

The main code, templates and English messages of [Spring Petclinic](https://github.com/spring-projects/spring-petclinic)
at commit `6b2ad3e`, under the Apache License 2.0 in [LICENSE.txt](LICENSE.txt).

Changed for the example:

* Its schema and data files (`src/main/resources/db/`) are removed, `spring.sql.init.mode` is `never`, and the
  Postgres profile's address is one that can't resolve, so the database is the loop's to infer.
* Its tests, static files, other languages' messages and MySQL profile are removed, and its build is cut to what the
  application needs, with this repo's plugin.
* `testing/airgap-local-start.json` is the loop's settings, and `testing/airgap-behaviours.json` the behaviours its
  explorer found, approved, which each start replays.
* `on-postgres/` holds the settings for a run on a real Postgres, made with the approved schema, which replays the
  same behaviours.
