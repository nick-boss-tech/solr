# solrj-headers-timing-linux-r2-20261221 assessment

Head 2c676378149109da03e734cfba9b46255cc63263, parent 9f8635aa711fb8757bcf11a9311dd5cce3fe8052, clean before and after.
All nine literal commands exit 0, serialized, own outer capture, heartbeat each leg.
Deviation: HEADERS_GRADLE=/home/hatch/workspace/tools/solr-gradle.sh (isolated Gradle 9.7.0, JDK 21.0.12.1+1, IPv4/proxy relay) instead of ./gradlew, per gate allowance for unavailable wrapper. No agent, no policy change, security manager left enabled.
Each test leg: fresh single-test XML JettyHeadersTimingTest tests=1 skipped=0 failures=0 errors=0. Seal complete=true ok=true, SHA256SUMS verified OK.

Control 01: uncut 5/5 committed reused present; commitCut 5/5 committed reused, matched_headers 5, sampled 5, shut_ids none at headers (input open), present 0, unmarked_shutdown 4.
04-sample seed AC04756118EE9E42 immediate n=200: committed 15, reused 22, refused 165, marked 185, unmarked_shutdown 6, matched_headers/sampled 22, sampled_commits 15, shut_ids [sample-immediate-0, sample-immediate-12, sample-immediate-19] (3 of 200 attempts, 3 of 22 sampled, 0 of 15 sampled commits), shut_then_commit_ids [].
05-sample seed A1242805599BA03C immediate n=200: committed 13, reused 18, refused 172, marked 187, unmarked_shutdown 4, matched_headers/sampled 18, sampled_commits 13, shut_ids [sample-immediate-0] (1 of 200, 1 of 18 sampled, 0 of 13 sampled commits), shut_then_commit_ids [].
Delayed sample legs: no shut observations (matched_headers 0, all refused/marked).
Baseline/sham immediate committed: 02-baseline 12, 03-sham 17 (seed AC04), 06-sham 13, 07-baseline 11 (seed A124). Observer deltas in seal/observer-deltas.json: sample minus sham committed -2 (AC04) and 0 (A124) per 200.
Warm failures 0 every leg. Uncut 20/20 committed reused present every natural leg.

Reading: input=shut was observable at the headers callback in 4 immediate sample trials, but in none of them did a commit follow, so this run gives no shut-then-commit hit. No stream ID, non-delivery, safe replay, or LB/Cloud inference.
