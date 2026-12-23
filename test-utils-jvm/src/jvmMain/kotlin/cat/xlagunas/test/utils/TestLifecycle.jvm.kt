package cat.xlagunas.test.utils

import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

actual abstract class TestLifecycle : TestRule {
    actual abstract fun wrap(test: () -> Unit)

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate() = wrap { base.evaluate() }
        }
}
