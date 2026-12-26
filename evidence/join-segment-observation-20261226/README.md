# Segment-layout diagnostic evidence

The seven leg records preserve the assigned commands, times and exits. Each test leg contains a sanitized copy of its fresh JUnit XML and a bounded console extract. The XML omits host name, properties and system stderr. Full original logs and reports remain in private Linux scratch. The probe modifies only the test file and was reversed by the final leg. Both negative assertions occurred before convergence. This diagnostic does not establish a natural random-seed failure rate or incorrect production hits.

Source head `61b61cede24bcd9692d71a032554139d7f4ed375`, JDK 21.0.13, seed `6A3E5A0126122602`, normal test security, one test JVM and at most two Gradle workers. Exclusive host lock held throughout. The original method and the single-segment control passed. Parent-split and child-split legs exited 1 with the expected assertions. All other legs exited 0.
