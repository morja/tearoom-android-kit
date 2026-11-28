plugins {
    id("com.android.library")
}

// Apps depend on "one.tearoom:widgets"; the composite build substitutes this project (ADR-0001).
// The home-screen widget look after Weatherfold's model (ADR-0011): the user's widget look with its
// background steps and the text colour from the wallpaper, the palette, the painting on RemoteViews,
// the size mechanism and the layout rules of the widget sheet. Optional, no theme layer, no text and
// no resources: each app keeps its layouts, shapes, type roles and start look.
group = "one.tearoom"
version = "1.0.0"

android {
    namespace = "one.tearoom.widgets"
    compileSdk = 36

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
    // The palette is computed from the kit's looks; apps that name this module get them too.
    api(project(":looks"))
    implementation("androidx.annotation:annotation:1.9.1")

    testImplementation("junit:junit:4.13.2")
    // Text measured with the real font and leaves taken from laid-out views, with Robolectric's native graphics.
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.test:core:1.6.1")
}
