# Cloud trace guard: isolated unit tests

Eight fake-API and temporary-file tests passed on isolated Linux. They covered duration, a log-growth threshold, ambiguous enable, inherited and explicit level restoration, an external level change, symlink rejection, simulated controller death, and simulated emergency growth handling. The guard did not contact Solr or touch live logging.

The tests exercise the guard's logic but do not launch the independent emergency subprocess. A second review identified that the controller currently does not wait for the emergency child to signal readiness before enabling logging. Therefore this head must not be used on the TEST cloud: a successor should add a readiness handshake and exercise real child-process startup, controller termination and verified restoration using a fake shared API. These tests do not guarantee recovery from host failure or prolonged network loss.

Source `18a89e670e175f1bc70788bc0d3b8b96b06de4cc`; Python 3; actual command exit 0. No Solr source or live configuration was changed.
