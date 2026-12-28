# Roadmap

What is planned for Cloud ALM Link for ADT. Each item lands as its own pull request; the order
within a section is the intended order, not a promise of dates.

## Under consideration

Candidates for a next release. Nothing here is decided yet.

- **Stricter checks of IDs.** Check transport and feature IDs everywhere before they become part of a
  URL.
- **Open in Cloud ALM in the background.** Look up the feature of a transport without blocking
  Eclipse while Cloud ALM answers.
- **Objects in a namespace.** Show transports and features for objects such as `/NAMESPACE/CLASS`.

## Released: 1.1.0 (December 28th, 2026)

- **One Cloud ALM tenant per ABAP project.** An ABAP project can have its own Cloud ALM connection
  in its project properties. Projects without one use the workspace settings. The client secret
  stays in Eclipse Secure Storage.
- **Tenants in extension landscapes.** Get the token for a region such as `eu10-004` from its main
  region, so that these tenants can connect
  ([#36](https://github.com/consetto/cloudalmlink/issues/36)).
- **Document links.** Open documents (`7-...`) from ABAP comments by their UUID, because the document
  page of Cloud ALM does not accept the ID. This needs the API scope `calm-api.documents.read`
  ([#38](https://github.com/consetto/cloudalmlink/issues/38)).
