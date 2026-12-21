# solrj-writer-shapes-linux-r1-20261221
Head e9203237a395f16250193fe3f0195956f5c44677 parent/base 54714b9e3914bf52c880d418086fab3059fa14e3, live fork ref verified, checkout clean before/after each leg.
Recovery: prior claimed runner died in VM restart 2026-12-21T18:34Z before any leg (outer empty); this watch reran all 3 legs serialized under queue flock, heartbeat before each leg.
Deviation: SOLR_GRADLE=~/workspace/tools/solr-gradle.sh (host Gradle 9.7.0/JDK21 launcher, IPv4/proxy) instead of ./gradlew, as gate allows; own outer capture, full console.log per leg, fresh XML saved per seed before next run.
Leg1 seed AC04756118EE9E42 exit 0 132.0s tests=2 skipped=0 failures=0 errors=0 (testXmlShapes, testJavaBinShapes), 8 WRITER_SHAPE rows.
Leg2 seed A1242805599BA03C exit 0 42.3s tests=2 skipped=0 failures=0 errors=0, 8 rows identical values to leg1.
Leg3 spotlessJavaCheck exit 0 24.0s.
Rows both seeds: xml MAP first=[map-doc] second=[map-doc] rem=false 90/90; xml ITERATOR first=[iterator-doc] second=[] rem=false 95/36; xml MIXED first=[map-doc, iterator-doc] second=[map-doc] rem=false 149/90; xml CLEARED_MAP_ITERATOR first=[iterator-doc] second=[] rem=false 95/36; javabin MAP [map-doc]/[map-doc] rem=false 99/99; javabin ITERATOR [iterator-doc]/[] rem=false 99/75; javabin MIXED [map-doc]/[map-doc] rem=true 99/99; javabin CLEARED_MAP_ITERATOR []/[] rem=true 78/78. Delete/parameter assertions are inside the passing tests (JavaBin decoded docs/delete/parameter; XML doc IDs/delete/parameter retention); no assertion failure.
Scope: direct serialization/reserialization only; no Cloud, delivery, replay-safety or upstream-defect inference.
