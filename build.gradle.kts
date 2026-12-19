import java.util.Properties

plugins {
    id("java-library")
    id("xyz.jpenilla.run-paper") version "3.0.2"
    id("maven-publish")
    kotlin("jvm")
}


group = "com.shadowHunterRolesPlugin"
version = "1.0.0"

repositories {
    mavenLocal()
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
    repositories {
        mavenLocal()
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    // 测试源集复用主源集已缓存的 compileOnly 依赖，避免解析额外运行期传递依赖
    testCompileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

// 优先读取本机 gradle.local.properties，不存在时回退到 gradle.properties
val localPropertiesFile = layout.projectDirectory.file("gradle.local.properties").asFile
val localProperties = Properties().apply {
    if (localPropertiesFile.isFile) {
        // 以 UTF-8 读取，避免 Windows 默认编码破坏中文路径
        localPropertiesFile.reader(Charsets.UTF_8).use { load(it) }
    }
}

fun configValue(name: String): String? =
    localProperties.getProperty(name) ?: (project.findProperty(name) as String?)

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.withType<Javadoc>().configureEach {
    options.encoding = "UTF-8"
}

tasks.withType<org.gradle.language.jvm.tasks.ProcessResources>().configureEach {
    filteringCharset = "UTF-8"
}

tasks {
    runServer {
        // 本地测试服务端使用的 Minecraft 版本
        minecraftVersion("1.21.11")
        jvmArgs("-Xms2G", "-Xmx2G")
    }

    test {
        // 复用主源集编译类路径以提供 Paper 与 Adventure 等依赖
        classpath += sourceSets.main.get().compileClasspath
    }

    processResources {
        val props = mapOf("version" to version)
        filesMatching("plugin.yml") {
            expand(props)
        }
    }

}
kotlin {
    jvmToolchain(21)
}

// 将构建产物复制到 pluginCopyPath，未配置或目录不存在时跳过并输出提示
tasks.register<Copy>("copyPluginJar") {
    val localValue = localProperties.getProperty("pluginCopyPath")
    val dest = configValue("pluginCopyPath")?.let { project.file(it) }
    val source = if (localValue != null) "gradle.local.properties（本地覆盖）" else "gradle.properties（入库默认值）"
    val jarProvider = layout.buildDirectory.file("libs/${project.name}-${project.version}.jar")
    val valid = dest != null && dest.isDirectory
    from(jarProvider)
    // 无有效目标时写入占位目录，保证 doLast 仍执行诊断提示
    into(if (valid) dest!! else layout.buildDirectory.dir("copyPluginJar-no-target"))
    doFirst {
        logger.lifecycle("[copyPluginJar] 目标目录 = ${dest ?: "(未配置)"} ；来源 = $source")
    }
    doLast {
        if (dest == null) {
            logger.warn("[copyPluginJar] 未配置 pluginCopyPath ⇒ **本次未复制**（占位输出在 build/copyPluginJar-no-target）。" +
                    "请在 gradle.local.properties（不入库）里写 pluginCopyPath=<服务端 plugins 目录> 后重跑。")
        } else if (!valid) {
            logger.warn("[copyPluginJar] 目标目录不存在：$dest ⇒ **本次未复制**（占位输出在 build/copyPluginJar-no-target，" +
                    "没有自动创建该目录）。请在 gradle.local.properties 里把 pluginCopyPath 指向真实的服务端 plugins 目录。")
        } else {
            logger.lifecycle("[copyPluginJar] 已复制到 $dest ；来源 = $source")
        }
    }
}

tasks.named("build"){
    finalizedBy("copyPluginJar")
}
