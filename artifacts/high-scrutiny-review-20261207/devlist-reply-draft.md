Subject: Re: Flagging files as HIGH-SCRUTINY

Hi David,

+1, and I lean the same way you do: the compiled list. One observation
from the change that prompted this: solrconfig-minimal.xml already
carried guidance in its header steering feature-specific cases to a
separate config. The guidance did not prevent the change, and the
problem surfaced only after merge. Guidance inside a file speaks to
whoever is editing it; the flag has to fire on the PR itself.

I filed SOLR-18730 and opened the example as a PR so the scope is
concrete: https://github.com/apache/solr/pull/5463

Each file carries a one-line marker in its own comment syntax, within
the first 100 lines, with the reason: HIGH-SCRUTINY: <reason>. A script
compiles the markers into a single list, which also carries path rules
for directories where every file deserves the attention (the shipped
configsets, the shared collection1 test configuration, the security
package). A --verify mode fails when the committed list disagrees with
the markers, or when the labeler rule disagrees with the list, so
neither can drift as files move. The seed list is deliberately small:
six files and three path rules.

For the flag itself, the example wires the list into the existing PR
labeler as a high-scrutiny label. Two practical notes on that vehicle.
The label needs creating in the repository by a maintainer; the
labeler cannot create it with its current permissions. And as of
today the labeler and triage workflows fail at startup on every PR,
before any job runs, so no label can fire until that is fixed
upstream. Neither point changes the marking scheme, and that is
partly the argument for the compiled list as the artifact: consumers
can be repaired or replaced, the list and the reasons stay. The
natural second consumer is the PR triage bot, which could quote the
reason in its comment; the list is the input it would need, and I
kept that change out of the example so the marking scheme can be
judged on its own.

Does the shape match what you pictured?

Nick
