plugins {
    id("com.android.application") version "9.1.1" apply false
}

// Surface the root build failure as a GitHub Actions annotation so the
// exact error is visible on the run page / annotations API without
// needing to download logs. Harmless outside CI.
gradle.buildFinished {
    val failure = this.failure
    if (failure != null) {
        var cause: Throwable? = failure
        var depth = 0
        while (cause != null && depth < 6) {
            val message = (cause.message ?: cause.javaClass.name)
                .replace("%", "%25")
                .replace("\r", "%0D")
                .replace("\n", " | ")
                .take(3000)
            println("::error::JustEdit build failure: $message")
            cause = cause.cause
            depth++
        }
    }
}
