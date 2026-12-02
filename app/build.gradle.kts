plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
}

fun mqttConfig(name: String, defaultValue: String = ""): String {
    val value = providers.gradleProperty(name).orElse(defaultValue).get()
    return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
        .replace("\r", "\\r").replace("\n", "\\n") + "\""
}

android {
    namespace = "com.example.lentesinteligentes"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.lentesinteligentes"
        minSdk = 23
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        val mqttUrl = providers.gradleProperty("lentesMqttUrl")
            .orElse("ssl://broker.hivemq.com:8883").get()
        require(mqttUrl.startsWith("ssl://")) { "El broker MQTT debe usar ssl://." }
        buildConfigField("String", "MQTT_URL", mqttConfig("lentesMqttUrl", mqttUrl))
        buildConfigField("String", "MQTT_TOPIC", mqttConfig("lentesMqttTopic", "lentesinteligentes/demo/estado_7f3a"))
        buildConfigField("String", "MQTT_USERNAME", mqttConfig("lentesMqttUsername"))
        buildConfigField("String", "MQTT_PASSWORD", mqttConfig("lentesMqttPassword"))

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")
    implementation(platform("com.google.firebase:firebase-bom:34.5.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.android.gms:play-services-auth:21.3.0")
}