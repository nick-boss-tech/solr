(* Guided calibration model for SOLR-18756. Not a blind discovery input. *)
--------------------- MODULE PeerSyncWindow ---------------------
EXTENDS Naturals

CONSTANTS
  WindowSize,      \* leader retained version-window size (100)
  Gap,             \* failed-op adds appended while replica is down (10)
  NumRecords,      \* documents replicated before failure (300)
  LowThreshold,    \* replica low threshold derived from its recent versions (220)
  CommitInWindow   \* TRUE when a commit shortens the leader list below WindowSize

VARIABLES
  oldestLeaderVersion,
  completeList,
  requested,
  peerSyncUsed,
  indexReplaced,
  visibleDocs

vars == <<oldestLeaderVersion, completeList, requested, peerSyncUsed,
          indexReplaced, visibleDocs>>

Init ==
  /\ oldestLeaderVersion = NumRecords + Gap - WindowSize + 1
  /\ completeList = CommitInWindow
  /\ requested =
       IF (~completeList /\ oldestLeaderVersion < LowThreshold)
       THEN 0
       ELSE Gap
  /\ peerSyncUsed = (requested = Gap)
  /\ indexReplaced = ~peerSyncUsed
  /\ visibleDocs = IF peerSyncUsed THEN NumRecords + requested ELSE NumRecords + Gap

Next == UNCHANGED vars

ExpectedRecovery ==
  /\ (Gap <= WindowSize /\ Gap < NumRecords) =>
       /\ requested = Gap
       /\ peerSyncUsed
       /\ ~indexReplaced
       /\ visibleDocs = NumRecords + Gap
  /\ visibleDocs = NumRecords + Gap
================================================================
