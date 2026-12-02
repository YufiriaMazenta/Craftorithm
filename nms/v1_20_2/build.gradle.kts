repositories {
    maven("https://repo.tabooproject.org/repository/releases/")
}

dependencies {
    compileOnly(project(":core"))
    compileOnly(project(":nms:common"))
    compileOnly("ink.ptms.core:v12002:12002:universal")
    compileOnly("com.google.guava:guava:33.2.0-jre")
    compileOnly("it.unimi.dsi:fastutil:8.5.18")
    compileOnly("com.crypticlib:bukkit:${rootProject.findProperty("crypticlibVer")}")
    compileOnly("com.crypticlib:bukkit-util:${rootProject.findProperty("crypticlibVer")}")
    compileOnly("com.crypticlib:common-compat:${rootProject.findProperty("crypticlibVer")}")
}