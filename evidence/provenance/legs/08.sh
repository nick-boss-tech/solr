#!/bin/bash
set -u
git diff --exit-code HEAD -- && test -z "$(git status --porcelain)"
