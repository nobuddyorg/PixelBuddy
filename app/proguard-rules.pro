# Keep rules for PixelBuddy. None needed; libraries ship their own consumer rules.

# Kotlin checks that every non-null parameter of a public function really is not null, so that a null from Java code
# fails early with a clear message. R8 already drops the messages by default. PixelBuddy's own code is Kotlin and the
# checks never fire in a working app, so release builds drop the checks too (about 28 KB of code).
# Supported from AGP 9.0: https://developer.android.com/topic/performance/app-optimization/global-options
-processkotlinnullchecks remove
