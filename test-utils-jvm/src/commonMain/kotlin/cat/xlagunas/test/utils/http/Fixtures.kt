package cat.xlagunas.test.utils.http

/** Content of `src/commonMain/fixtures/<path>`, compiled into this module by the `generateFixtures` task. */
fun fixture(path: String): String =
    generatedFixtures[path]
        ?: throw IllegalArgumentException("Fixture not found: $path")
