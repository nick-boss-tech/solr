#!/bin/bash
set -u
./gradlew :solr:solrj:openApiGenerate :solr:api:compileJava :solr:core:compileJava -Pvalidation.errorprone=true --no-build-cache
