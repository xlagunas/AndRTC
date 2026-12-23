package cat.xlagunas.test.utils

actual abstract class TestLifecycle {
    actual abstract fun wrap(test: () -> Unit)
}
