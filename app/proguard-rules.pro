# Add project specific ProGuard rules here.
# Keep Room entities/DAOs and domain models if minification is enabled in release builds.
-keep class com.celllock.app.domain.model.** { *; }
-keep class com.celllock.app.data.** { *; }
