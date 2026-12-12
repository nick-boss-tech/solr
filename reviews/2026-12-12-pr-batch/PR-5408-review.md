# Review: PR 5408 — Magpie security workflow configuration

Reviewed head `3782a70049494462fb351470b6a0bb2e48caf163`, base snapshot `81bb7dc1aba9f545b0b091a80c1b3ffbdd99a856`. [Pull request](https://github.com/apache/solr/pull/5408).

## Finding: copied framework links resolve outside the Solr checkout

The configuration files live immediately under `.apache-magpie-overrides/`, but retain links such as `../../../skills/security-issue-import/SKILL.md` and `../../../AGENTS.md#confidentiality-of-the-tracker-repository` from the Magpie template. From this location those paths escape the Solr repository; installing Magpie separately does not make them point to its skill files. Examples occur in `canned-responses.md`, `fix-workflow.md`, `project.md` and `security-model.md`. Several are presented as the authority for confidentiality, response handling or fix workflow, so a PMC member navigating the shared configuration cannot follow them to the intended instructions. Use stable links to the relevant Magpie documentation or paths resolved by the actual installation mechanism, and distinguish Solr's own AGENTS.md from Magpie's. This is a navigation/documentation problem; I have not shown that Magpie's runtime itself follows these links or that confidential information is exposed.

## Other decisions and limits

The public discussion already identifies TODOs, supported project scope and the need for PMC decisions. The author subsequently incorporated project-specific values, so the earlier comment describing almost all files as untouched templates is stale. Current copied canned responses are close to the [published reporting procedure](https://solr.apache.org/security-reporting.html), with intentional deviations and unreviewed drafts marked in the file. Adopting them, dashboard routing, security scope and release-train settings remain PMC decisions rather than conclusions established by this review. The opt-in plugin installation and separate personal privacy/write policy mean this patch alone does not enable security automation.

I inspected the configuration and documented workflows, not a live private case or end-to-end Magpie execution. Captured Gradle check passed; I ran no tests. Head was verified current. No public review was posted.
