plugins { kotlin("jvm"); application }
kotlin { jvmToolchain(17) }
dependencies { implementation("com.federis.edge:core:0.1.0-preview.5"); implementation("com.federis.edge:catalog:0.1.0-preview.5") }
application { mainClass.set("com.federis.edge.sample.checks.ChecksKt") }
kotlin.sourceSets["main"].kotlin.srcDir("../app/src/main/shared/kotlin")
