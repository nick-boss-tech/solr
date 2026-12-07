Subject: Re: Flagging files as HIGH-SCRUTINY

Hi David,

+1, and I lean the same way you do: the compiled list. One observation
from the change that prompted this: solrconfig-minimal.xml already
carried guidance in its header steering feature-specific cases to a
separate config. The guidance did not prevent the change, and the
problem surfaced only after merge. Guidance inside a file speaks to
whoever is editing it; the flag has to fire on the PR itself.

I put together a small example so the scope is concrete:
https://github.com/nick-boss-tech/solr/tree/high-scrutiny-example

Each file carries a one-line marker in its own comment syntax, within
the first 100 lines, with the reason: HIGH-SCRUTINY: <reason>. A script
compiles the markers into a single list, which also carries path rules
for directories where every file deserves the attention (the shipped
configsets, the shared collection1 test configuration, the security
package). A --verify mode fails when the committed list disagrees with
the markers, so the list cannot drift as files move. The seed list is
deliberately small: six files and three path rules.

For the flag itself, the example wires the list into the existing PR
labeler as a high-scrutiny label, which works with the automation
already in place once a maintainer creates the label in the
repository (the labeler cannot create it with its current
permissions), and the rule labels pull requests after the
configuration lands, not the one that introduces it. The natural home for the flag is probably the PR
triage bot, which could quote the reason in its comment; the compiled
list is the input it would need. I kept the bot change out of the
example so the marking scheme can be judged on its own.

I have filed SOLR-18730 for this and will open the example as a PR
against it. Does the shape match what you pictured?

Nick
