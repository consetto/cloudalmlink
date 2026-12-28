# Cloud ALM Link for ADT

Cloud ALM Link integrates SAP Cloud ALM with ABAP Development Tools (ADT) in Eclipse, allowing you to navigate seamlessly between your ABAP development environment and Cloud ALM.

Detailed information can be found at https://cloudalmlink.consetto.com/

## Prerequisites

- Java 21 or newer
- Eclipse IDE 2026-06 or newer (the oldest release the current ADT installs on)
- ABAP Development Tools (ADT) installed
- A service key for the Cloud ALM API with the scopes below. SAP describes how to create one in
  [Enabling SAP Cloud ALM APIs](https://help.sap.com/docs/cloud-alm/apis/enabling-sap-cloud-alm-apis?locale=en-US).

| Scope | Needed for |
| --- | --- |
| `$XSMASTERAPPNAME.calm-api.features.read` | Features of transports, **Test Connection** |
| `$XSMASTERAPPNAME.calm-api.documents.read` | Opening documents (`7-...`) from comments |

Without the documents scope everything except opening documents works. **Test Connection** does not
check that scope. In the browser, Cloud ALM opens with your own user and its authorizations.

## Installation

The plugin can be installed directly into your Eclipse IDE using the standard "Install New Software" feature.

1. Open Eclipse and navigate to **Help > Install New Software...**
2. In the "Work with" field, add the following update site URL:
   ```
   https://cloudalmlink.consetto.com/latest
   ```
3. Select **Cloud ALM Link** from the list of available software.
4. Click **Next**, accept the license agreement, and click **Finish**.
5. Since version 1.0.0 the plugin is PGP-signed. Eclipse asks once whether to trust the signing key
   *Consetto Cloud ALM Link (https://cloudalmlink.consetto.com) &lt;calmlink@consetto.com&gt;*.
   Check that its fingerprint is
   ```
   A127 CCF4 BD28 AFD4 76C0  D5E8 20BB F269 BAF6 8DBC
   ```
   then select it and click **Trust Selected**. Later updates signed with the same key install
   without asking.
6. Restart Eclipse when prompted.

## Configuration

Before using the plugin, you need to configure your Cloud ALM tenant settings:

1. Go to **Window > Preferences** (or **Eclipse > Preferences** on macOS)
2. Navigate to **ABAP > ADT Cloud ALM Link**
3. Enter your Cloud ALM settings:
   - **Tenant**: Your Cloud ALM tenant name (e.g., `mycompany`)
   - **Region**: Your Cloud ALM region (e.g., `eu10`), exactly as in the address of your Cloud ALM, including a suffix such as in `eu10-004`
   - **Client ID**: Your Client ID
   - **Client Secret**: Your Client Secret. It is kept encrypted in Eclipse Secure Storage, not in the workspace preferences; a secret saved by an older version is moved there on first use.
   - **Enable Demo Mode**: Try the plugin with sample data, no Cloud ALM connection required
4. Click **Test Connection** to check the values before you apply them. It requests a token and reads one feature, and tells you which step failed.

### One Cloud ALM tenant per ABAP project

These settings apply to every ABAP project in the workspace. To connect an ABAP project to another tenant:

1. Right-click the project, select **Properties** and go to **ABAP Development > Cloud ALM Link**
2. Select **Enable project specific settings** and enter tenant, region, client ID and client secret

The project then uses only its own settings; if they are incomplete, the workspace settings are not used instead. Tenant, region and client ID are saved in the project's `.settings` folder and are part of a shared or exported project. The client secret is not: it stays in Eclipse Secure Storage on your computer.

If Cloud ALM cannot be asked, for example because the client secret is wrong, the transport view shows **Not retrieved** in the Feature column and what to check in Feature Title, instead of **No Feature**.

## Features

### Show Transports and Features

View the transports and Cloud ALM features associated with an ABAP object:

- Right-click in the ABAP source editor and select **Show Transports and Features**
- Right-click on an ABAP object in the **Project Explorer** and select **Show Transports and Features**
- Or use the keyboard shortcut **Ctrl+Alt+6** (Cmd+Option+6 on macOS)

Results are displayed in the **Cloud ALM Transports** view, showing transport ID, title, feature, status, responsible person, and more. Use the search field to filter across all columns in real-time.

### Open Feature from Transport Organizer

Right-click on a transport request in the Transport Organizer or Transport Editor and select **Open in Cloud ALM** to open the corresponding transport in Cloud ALM.

### Open in Transport Organizer

From the **Cloud ALM Transports** view, right-click any row and select **Open in Transport Organizer** to open the transport directly in ADT's Transport Editor.



### Cloud ALM Links in Comments

The plugin automatically detects Cloud ALM IDs in your ABAP source code comments and makes them clickable:

- **Features**: IDs starting with `6-` (e.g., `6-1234`)
- **Tasks/Requirements**: IDs starting with `3-` (e.g., `3-144444`)
- **Documents**: IDs starting with `7-` (e.g., `7-5678`); opening them needs client ID and client secret, and the [documents scope](#prerequisites)
- **Libraries**: IDs starting with `15-` (e.g., `15-9012`)

To use this feature:
1. Add a Cloud ALM ID in a comment, for example:
   ```abap
   * Implementation for feature 6-1234
   " Fix for task 3-144444
   ```
2. Hold **Ctrl** (Cmd on macOS) and hover over the ID
3. Click **Open in Cloud ALM** to open the feature or task in your browser


## Building

The plugin, feature and p2 update site are built with Maven and [Tycho](https://github.com/eclipse-tycho/tycho) (JDK 21, Maven 3.9.9+):

```bash
./mvnw verify                            # against the oldest supported Eclipse (pom.xml: eclipse.release)
./mvnw verify -Declipse.release=latest   # against the newest Eclipse release
```

Releases: set the version, merge the PR, then push a tag `vX.Y.Z` matching `Bundle-Version`. The release workflow builds the update site and attaches `cloudalmlink-updatesite-X.Y.Z.zip` to a draft GitHub release.

The update site lands in `com.consetto.adt.cloudalmlink.site/target/repository` (and as a `.zip` next to it). CI runs both builds on every pull request and weekly, because SAP only publishes the newest ADT. See [TESTING.md](TESTING.md) for the unit tests and what needs a manual check in Eclipse.

## License

This project is licensed under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0).

Copyright (c) Consetto GmbH.

## Contributing

Contributions are welcome! Feel free to submit issues and pull requests.
