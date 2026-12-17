import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.tasks.wrapper.Wrapper

plugins {
    kotlin("jvm") version "2.5.0"
    id("com.gradleup.shadow") version "9.6.1"
}

group = "org.ymyu"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
    maven("https://repo.papermc.io/repository/maven-public/")
}

val junitConsole by configurations.creating

dependencies {
    compileOnly("org.spigotmc:spigot-api:1.20.1-R0.1-SNAPSHOT")
    implementation(kotlin("stdlib"))

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.yaml:snakeyaml:2.2")
    junitConsole("org.junit.platform:junit-platform-console-standalone:1.10.2")
}

kotlin {
    jvmToolchain(17)
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    processResources {
        val props = mapOf("version" to project.version.toString())
        filesMatching("plugin.yml") {
            expand(props)
        }
    }

    jar {
        archiveClassifier.set("plain")
    }

    shadowJar {
        archiveBaseName.set("ThirtySecondsMC")
        archiveClassifier.set("")
        archiveVersion.set(project.version.toString())
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }

    test {
        useJUnitPlatform()
        // Windows + 中文工作区路径下 Gradle 9 的测试 worker 参数文件会乱码；
        // 因此使用下方的 junitTest（普通 JavaExec）执行测试，build/check 均依赖它。
        enabled = false
        testLogging {
            events("passed", "failed", "skipped")
        }
    }
}

val junitTest by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "通过 JUnit Platform Console 执行 Kotlin 单元测试与数据校验"
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath + junitConsole
    mainClass.set("org.junit.platform.console.ConsoleLauncher")
    args(
        "execute",
        "--scan-class-path", sourceSets.test.get().output.classesDirs.asPath,
        "--disable-banner",
        "--disable-ansi-colors",
        "--details=summary",
        "--fail-if-no-tests"
    )
}

tasks.check {
    dependsOn(junitTest)
}

tasks.wrapper {
    gradleVersion = "9.3.0"
    distributionType = Wrapper.DistributionType.BIN
    // 构建机可能无法访问 services.gradle.org；生成 wrapper 时不做 HEAD 校验
    validateDistributionUrl = false
}
