Subject: Re: Flagging files as HIGH-SCRUTINY

Hi David,

+1, and I lean the same way: the compiled list. One observation from
the change that prompted this: solrconfig-minimal.xml already carried
guidance steering feature-specific cases to a separate config, and the
change landed anyway; it surfaced only after merge. Guidance inside a
file reaches the editor. The flag has to fire on the PR itself.

I filed SOLR-18730 and opened the example as
https://github.com/apache/solr/pull/5463: in-file markers with the
reason, compiled into one list the PR labeler reads. The details and
the open questions are in the PR.

Does the shape match what you pictured?

Nick
