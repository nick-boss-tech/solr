# [PR 5514](https://github.com/apache/solr/pull/5514) · Branch protection

Merged. Head `0a8e01d675eba1323cc38af1dfd64e169c83e921`; base and merge base `6ed5127fea4e89e26bfe9739c031607fe0587379`.

**No actionable finding in the configuration diff.** The change adds `branch_9_12` to the same `.asf.yaml` protected-branches list as the adjacent release branches. It does not specify or prove the settings GitHub actually applied; ASF automation and live branch protection were not inspected. The captured checks show five passes. No tests or formatting ran on Windows. No upstream action was taken.
