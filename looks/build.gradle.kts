plugins {
    id("com.android.library")
}

// Apps depend on "one.tearoom:looks"; the composite build substitutes this project (ADR-0001).
// The colours of Paperboat's five looks from one hue (ADR-0009): the calculation, the watercolour picture
// and its tint. Optional, and no theme layer: each app maps the Scheme to its own tokens (ADR-0004).
group = "one.tearoom"
version = "1.1.0"

android {
    namespace = "one.tearoom.looks"
    compileSdk = 36

    // The picture lands in the app's resources; the prefix keeps it clear of the app's own names.
    resourcePrefix = "looks_"

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    // The tint at the Android boundary (Wash.tinted), drawn with Robolectric's native graphics.
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.test:core:1.6.1")
}
