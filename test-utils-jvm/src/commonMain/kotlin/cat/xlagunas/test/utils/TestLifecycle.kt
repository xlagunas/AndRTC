package cat.xlagunas.test.utils

/**
 * Set-up and clean-up around a test. On the JVM it is also a JUnit rule (`@get:Rule`); common
 * tests, which have no rules, call [wrap] themselves.
 */
expect abstract class TestLifecycle() {
    /** Runs [test] between this object's set-up and clean-up. */
    abstract fun wrap(test: () -> Unit)
}
