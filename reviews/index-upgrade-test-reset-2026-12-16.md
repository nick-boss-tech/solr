# Index-upgrade TEST reset and old-format restore

On 2026-12-16 the disposable two-node TEST cloud was reset after the failed concurrent-write run. This is preparation for another test, not a successful upgrade or proof of the public PR.

Before stopping, both replicas reported 522,265 documents and the 20 projected sample documents matched. The previous temporary latest-version merge policy was still present on the leader. The original backup metadata matched SHA-256 `3900d19055067a19e970be5c16110c9594b5570fa91ddb53b7a259a5195cd5ab`; space and inode checks on the mounted instance and backup filesystems were satisfactory. This metadata check does not check every backup file.

The exact Supervisor program and Java instance/port were checked on each host. Both TEST programs were stopped; their original JVM PIDs were absent, both 8995 listeners were unreachable, and Supervisor showed both stopped. They were then started through the same programs, with new JVM PIDs. This terminated the old JVM-resident stream runners; it is not evidence about the previous streams' delivery outcome.

After restart both replicas were ACTIVE, and both policy descriptions showed the ordinary tiered policy. The authenticated Collections API restore of the single disposable control from the previously used `snapshot.261214-200002` backup was submitted under unique async ID `gapcontrolrestore50ebe61724814b58bf55ac17f4d240aa` and reported `completed`. It replaces the partially upgraded control and its previous test writes. The private submission record remains on the maintenance host.

The post-restore baseline check verified the expected build `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`, 8 GiB maximum heap, ZooKeeper chroot, one shard, two active NRT replicas and intended configset. Each replica reported 522,265 documents and two eligible old segments by the core check-only API. Both segments on each replica reported `minVersion=9.12.3` and `version=10.6.1`. Twenty projected sample documents matched across replicas. The private baseline SHA-256 is `06ee34dd077a7f702f0f2a9ed31d0d8b4e6bc6e675fcf1333f61499a0b8d74a1`. Count and sampled fields are not a whole-index equality or durability proof.

No upgrade or new writer was started during this reset. A subsequent diagnostic must bind its observations to the stream responsible for any stall rather than inferring that connection from a previous run.
