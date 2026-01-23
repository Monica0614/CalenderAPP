plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("kotlin-kapt") // 注解处理器
}

android {
    namespace = "com.example.calendarapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.calendarapp"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    
    packaging {
        resources {
            // 解决 groovy-dateutil 和 groovy 库之间的 release-info.properties 冲突
            pickFirst("META-INF/groovy-release-info.properties")
            // 解决 groovy-dateutil 和 groovy 库之间的 INDEX.LIST 冲突
            pickFirst("META-INF/INDEX.LIST")
            // 解决 ical4j 和 groovy-dateutil 库之间的 META-INF 文件冲突
            pickFirst("META-INF/groovy/org.codehaus.groovy.runtime.ExtensionModule")
            // 排除所有可能冲突的 META-INF 文件
            excludes += listOf(
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md",
                "META-INF/NOTICE.md",
                "META-INF/DEPENDENCIES",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/*.kotlin_module"
            )
            // 对于其他冲突的 META-INF 文件，使用 pickFirst 策略
            pickFirsts += listOf(
                "META-INF/groovy-release-info.properties",
                "META-INF/INDEX.LIST",
                "META-INF/groovy/org.codehaus.groovy.runtime.ExtensionModule",
                "META-INF/groovy/org.codehaus.groovy.runtime.*",
                "META-INF/services/org.codehaus.groovy.*"
            )
            // 合并策略，避免重复文件
            merges += listOf(
                "META-INF/NOTICE",
                "META-INF/LICENSE"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions {
        jvmTarget = "11"
    }
}
val roomVersion = "2.6.1" // 最新稳定版
val ical4jVersion = "3.2.14" // ical4j 库版本
dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    // Room


    implementation("androidx.room:room-runtime:$roomVersion")
    kapt("androidx.room:room-compiler:$roomVersion") // Kotlin 注解处理器
    implementation("androidx.room:room-ktx:$roomVersion") // 协程支持
    
    // ical4j 库用于解析 .ics 文件
    implementation("org.mnode.ical4j:ical4j:$ical4jVersion")
    
    // 启用核心库的desugaring以支持Groovy 3.0.17的特性
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")

}