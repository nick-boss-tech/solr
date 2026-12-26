#!/bin/bash
set -u
./gradlew check -x test -Prefguide.include=false
