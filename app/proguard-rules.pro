# Keep rules for PixelBuddy. None needed; libraries ship their own consumer rules.

# R8's default for Kotlin's null checks (remove_message) is kept on purpose (#245): it drops their messages but keeps
# each check, so a null from Java or the platform still fails where it comes in. `remove` would act on every library
# in the APK too, not only PixelBuddy's code.
