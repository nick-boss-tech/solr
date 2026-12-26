#!/bin/bash
set -u
./gradlew :solr:core:check :solr:api:check :solr:solrj:check -x test
