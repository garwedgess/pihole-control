# Rewrite of unpublished history

24 December 2026, before PA-1 Batch F2a. The repository is public, and some commits that had not been pushed contained
details that do not belong in it: names of other projects on the development machine in an earlier form of the lock
plan, the names of two local container images that are not this project's, and a description of another project in the
incident record.

- Rewritten: commits after the audit baseline `e042473`. The baseline and everything published are unchanged.
- Changed in them: those details, and references to commit identifiers, which now name the new commits.
- Not changed: app code, build files, tests, authors, dates and order. One commit that only removed the names became
  empty and was dropped.
- Checked: every old commit against its new one, file by file; no other difference.
- The release APKs recorded in earlier reports were built from the commits as they were. Their checksums still name
  those files, and the commit beside them now names the commit with the same app and build files.

The mapping of old to new identifiers and a copy of the old commits are kept outside the repository. Nothing was pushed,
and nothing was expired or deleted from the local repository.
