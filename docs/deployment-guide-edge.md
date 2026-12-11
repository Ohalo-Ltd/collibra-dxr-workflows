# Deploying the DataXray workflows — Collibra Cloud + Edge edition

This guide is for the **`collibra-data-xray-workflows-cloud-edge-<version>.zip`** bundle: Collibra Cloud reaching an on-premises (or otherwise firewalled) DataXray through a **Collibra Edge site**. If Collibra can reach your DataXray directly over HTTPS, use the on-prem edition and [deployment-guide.md](deployment-guide.md) instead.

Everything is done through the Collibra and DataXray user interfaces; no command line is required.

## How it works

The workflows never open a network connection themselves. Every call to DataXray is a Collibra **External API task**, which Collibra hands to your Edge site; the Edge site makes the HTTP request inside your network using an **HTTP connection** that holds the DataXray host and credentials, and returns the response to the workflow. The workflows only need to know the **name** of that connection.

Because an External API task is asynchronous and its response is limited in size, the Edge edition fetches results **one page at a time** (25 files per request by default) and imports each page as it arrives. A search that matches thousands of files therefore takes roughly one to two seconds per 25 files; the nightly sync runs the same way, unattended.

## Prerequisites

| # | Requirement | How to check |
|---|---|---|
| 1 | **Collibra Cloud** (Collibra Data Intelligence Platform, cloud-hosted), with the Workflow Designer / workflow import feature. Tested against Collibra 2026.09. | Settings → Workflows → Definitions shows an **Upload** button. |
| 2 | An **Edge site** that is installed, **healthy**, and has **network access to DataXray** on its HTTPS port. Tested against Edge 2026.6. | Settings → Edge → the site's status is *Healthy*. From the Edge host, `curl -sI https://<data-x-ray-host>/` answers. |
| 3 | A **DataXray user** for the integration: a local (username + password) account with **level 2** access (or higher) to every datasource the workflows should see — with less, DataXray returns files without their classifications. The Edge connection authenticates with HTTP Basic auth using this account. Tested against DataXray 7.x. | Log in to DataXray with the account and open the datasources. |
| 4 | A Collibra global role with **Manage connections and capabilities** (or System administration) to create the HTTP connection. Note: the `DataXray Admin` role created by the configure workflow does **not** include this permission. | Settings → Edge → the site → **Connections** → *Create connection* is available. |
| 5 | The six ZIPs from the `cloud-edge` bundle. | The bundle's file names end in `.zip` and there is no `-onprem-` in the bundle name. |

## Step 1 — Create the HTTP connection on the Edge site

1. In Collibra go to **Settings → Edge**, open your Edge site and its **Connections** tab.
2. Click **Create connection** and choose the **HTTP** connection type.
3. Fill in:
   - **Name**: `data-xray` (the workflows use this name by default; any other name works if you set it on each workflow in Step 4).
   - **Host**: the DataXray base URL as your browser sees it, for example `https://dataxray.example.com` (no trailing path).
   - **Authentication**: **Basic** — the DataXray integration account's username and password. (DataXray also accepts OAuth 2.0 client-credentials only if your DataXray is configured for it; Basic is the tested path.)
   - **Test connection path** (optional): `/api/v1/classifications`.
4. Save and click **Test connection**. A green result means the Edge site can reach DataXray with those credentials.

The same connection is shared by all four DataXray-calling workflows.

## Step 2 — Import the six workflow ZIPs

Settings → Workflows → Definitions → **Upload**, once per ZIP. Order does not matter. The process ids are identical to the on-prem edition, so importing the Edge edition over an existing on-prem installation **replaces it in place** and keeps the start-role settings. Collibra drops configuration variables the new edition does not declare, so the Bearer token must be re-entered if you ever switch back to the on-prem edition.

## Step 3 — Enable each workflow and run *Configure DataXray Workflows*

Enable each definition (▶), then start **Configure DataXray Workflows** once as a Collibra administrator. It creates the DataXray operating model and access roles exactly as in the on-prem edition. Re-run it whenever you import a workflow after the first run.

## Step 4 — Set the configuration variables

Settings → Workflows → Definitions → select a workflow → **Variables**:

| Workflow | Variable | Value |
|---|---|---|
| Search DataXray, Sync DataXray Classifications, Sync DataXray Classification (Nightly), Sync DataXray Files (Nightly) | **Edge HTTP connection name (DataXray)** | The connection name from Step 1 (`data-xray` unless you chose another). |
| Search DataXray | **DataXray results per request (1-100)** | Leave at `25`. Lower it only if a DataXray page exceeds Collibra's response limit (see *Limits*). |
| Search DataXray and the two classification syncs | **DataXray Base URL (deep links only)** | Optional. Used only to build links from Collibra assets back to DataXray; leave the placeholder to skip links. |
| Configure DataXray Workflows | **Sync extractor values to file assets (true/false)** | Optional, default `false`. Set `true` and run Configure again to have every sync copy the values DataXray's extractors found onto the file assets, for display; it does not change what a search matches. See [Optional: extractor values on file assets](file-asset-lifecycle.md#optional-extractor-values-on-file-assets). |

Only Sysadmins and roles with the *Workflow administration* permission (such as **DataXray Admin**) see the **Variables** section.

There is **no Bearer token** in this edition: credentials live on the Edge connection.

**Rerun DataXray Search** has no DataXray settings (from v2.11): every rerun, manual or nightly, uses the connection name, results per request and Base URL set on **Search DataXray**. Collibra cannot save the rerun's own settings page once Configure has set who may run it. Its one hidden variable, **Headless**, stays at `false`.

## Step 5 — Assign roles and run

Identical to the on-prem edition: members of `DataXray User` may run the search and sync workflows; `DataXray Admin` and Sysadmins edit the variables above.

Run **Sync DataXray Classifications** first — it is mandatory in this edition: searches and reruns translate classifications to DataXray's internal ids stored by that sync (attribute *DataXray Index ID*), and refuse to run for a classification it has not synced. Then **Search DataXray** from the **+ Create** menu. Results appear in your task inbox after a few seconds (the search is asynchronous in this edition). Importing and reruns page through the results; the nightly jobs run unattended at 02:00 and 02:30 server time.

The search results task works as in the on-prem edition (see *Using the workflows* in [deployment-guide.md](deployment-guide.md#using-the-workflows)): three independent options, **Import now**, **Keep in sync nightly** (tag `dataxray-keep-in-sync`) and **Create assets for new files found on later reruns** (unticked: tag `dataxray-no-auto-import`, so reruns only refresh file assets already in Collibra). A file asset that no saved search returns any more gets the status **Not in any search**; links that stop applying become *formerly returns* / *formerly classified by*. A status a person set and links people created are never changed. [file-asset-lifecycle.md](file-asset-lifecycle.md) has the details.

## Who can see what

The same guidance as the on-prem edition applies:

- The workflows refer to the **Collibra to DataXray Integration** community and its three domains only by their fixed IDs, and Configure never renames them. Renaming the community or the domains in Collibra is safe.
- **Keep the DataXray Classifications domain readable by everyone** who works with file or query assets. A user who cannot view a classification asset cannot see relations to it either (Collibra: "View permissions also impact asset relations"), so classifications moved into a restricted community silently disappear from file assets. From v2.9 the syncs find a classification wherever it lives (by asset type, matched by DataXray ID): one moved to another domain or community is updated in place, never duplicated, and keeps its file links — but keep it readable by everyone.
- **File assets and saved searches can be private.** Set view permissions on the **DataXray Files** and **DataXray Sync Filter** domains (view permissions can be set per domain, not only per community); no separate community is needed. Restrict the queries domain as well, because a query's *returns* links list file names. A user who cannot view a file asset does not see it through a query asset's relations either.
- **Moving file assets to another community is safe.** They keep syncing wherever they are: the integration's background tasks run as Collibra's **Workflow** user, which has no permission restrictions, and the check for an existing asset covers the whole instance, so no duplicate is created in the Files domain. See [Can file assets be moved to another community?](file-asset-lifecycle.md#can-file-assets-be-moved-to-another-community).
- **Extractor values (optional, off by default)** can be the sensitive data itself. If you turn them on (see [Optional: extractor values on file assets](file-asset-lifecycle.md#optional-extractor-values-on-file-assets)), make sure the **DataXray Files** domain, and any community file assets were moved to, is readable only by the people allowed to see those values.

## Upgrading from Data X-Ray to DataXray names

Releases before the DataXray rename call the product **Data X-Ray** and the queries domain **Data X-Ray Custom Queries**. After re-importing the workflows, run **Configure DataXray Workflows** once: it renames the community, the three domains (the queries domain becomes **DataXray Sync Filter**), the **DataXray File** asset type, the **DataXray ID**, **DataXray Index ID** and **DataXray Query** attribute types, the **DataXray Admin** and **DataXray User** roles and the six workflow definitions. It only renames an element that still has its old default name: one you renamed yourself keeps your name. The workflows refer to all of these by ID, so nothing else changes: settings, run permissions, tags (`dataxray-keep-in-sync`, `dataxray-no-auto-import`) and the Edge connection name (`data-xray` by default) stay as they are.

## Upgrading to v2.11

Re-import the workflows, then run **Configure DataXray Workflows** once. File assets are now linked to their labels, extractors and annotators with a new **classified by / classifies** relation instead of Collibra's *groups / is grouped by*, and *formerly groups* becomes **formerly classified by / formerly classifies**. The integration's existing *groups* links on file assets move over as each file is synced, and the nightly file sync moves the rest (up to 20,000 a night); a *groups* link a person created is left as it is. Saved searches keep linking their criteria with *groups*. Until Configure has run, file links keep using *groups*. See *Upgrading to v2.11* in [deployment-guide.md](deployment-guide.md#upgrading-to-v211). No extra DataXray requests.

**Rerun DataXray Search** no longer has DataXray settings of its own: every rerun, manual or nightly, uses the connection name, results per request and Base URL set on **Search DataXray**. Before v2.11, Collibra refused to save the rerun's settings page (`workflowWrongRoles` in `dgc.log`) once Configure had set who may run it, so its connection could not be changed, for example when moving from a test to a production DataXray. Check that Search DataXray's settings name the connection you want reruns to use; the values the rerun held before are discarded.

## Upgrading to v2.10

Re-import the workflows, then run **Configure DataXray Workflows** once.

- **Every manual rerun asks first.** *Rerun DataXray Search* stops at a **Rerun Options** task before it changes anything: it shows how many files DataXray matches now and up to how many are new to the search, and offers the search's three options again, prefilled from its tags (create assets for the new matching files on this run, keep in sync nightly, create assets for new files on later reruns). A user who did not import when the search ran can import from any rerun, and the sync options can be changed there without recreating the search. Sending it as prefilled behaves like a rerun before v2.10. To show the count, an interactive rerun sends one extra request before the task (one row, file ids only, well under 1 KB); headless nightly reruns do not. If DataXray cannot be reached for it, no task appears and the **Rerun Summary** says why.
- **DataXray Sync attribute.** Configure creates the **DataXray Sync** attribute type on the **DataXray File** asset type. Every import and rerun writes *Kept in sync nightly* or *One-time import* on the file assets it touches, and the nightly file sync keeps the value current for all of them. A file several searches return is kept in sync while any one of them is. Until Configure has run, the attribute is not written; everything else works.
- A rerun that would create more than 10,000 file assets, or break the 25,000 limit, is no longer refused outright: the Rerun Options task offers to refresh only the files already in Collibra instead.

## Upgrading to v2.9

Re-import the workflows. Nothing else is needed.

- **Rerun DataXray Search now asks DataXray about the files it stops returning, before its summary.** Until v2.8 a file a rerun parked waited for the 02:30 nightly to be looked up in DataXray; now the rerun runs that check itself at its end (same requests, same rules as the nightly: by DataXray Datasource ID + Object ID, 200 files per question, 25 answers per request). A file deleted in DataXray is **Not in DataXray** when the summary appears; one that merely stopped matching stays Not in any search and has its attributes and classification links refreshed at once (a removed label becomes *formerly groups*). The summary's *Checked with DataXray* row shows the counts. The nightly check still runs for files the orphan sweep parks (deleted sync filter), files back in DataXray, and anything a rerun could not finish checking.
- **A rerun that gets 0 results asks DataXray about every file it returned before.** Files DataXray still has are refreshed and left linked, and the summary says how many (an empty answer with the files still present points at DataXray's index or the search's criteria, not at deleted files). Only when DataXray has none of them — the search's whole datasource was deleted in DataXray — are they unlinked (*formerly returns*) and set to Not in DataXray; a status a person set is kept. Before v2.9 such a search kept its files until it was deleted.
- **DataXray Full Object ID.** Run **Configure DataXray Workflows** once after importing: it creates the **DataXray Full Object ID** attribute type and adds it to the **DataXray File** asset type. Every sync from then on writes `<datasource id>:<object id>` on each file asset (for example `108:Documents/Invoices/Invoice 1.pdf`) — the pair DataXray identifies a file by, the object id alone being unique only within its datasource — so file assets can be joined with DataXray exports and other processes on one value. The search results file (`results.csv`) gains a *Full Object ID* column with the same value. Until Configure has run, the attribute is simply not written.
- **Task titles** name the search and the time the run started (*Rerun Summary: Contracts 2026 (29 Oct 2026, 14:05 UTC)*), and every task shows the start time in its footer, so open tasks can be told apart without opening them.
- **Classifications are found wherever they live**: the syncs look classification assets up by asset type across the whole instance (matched by DataXray ID), so one moved out of the DataXray Classifications domain is updated in place, never duplicated, retired there if deleted in DataXray, and keeps its file links. New classifications are still created in that domain; the search form's pickers offer every classification wherever it lives. Keep them readable by everyone (see *Who can see what*).

The nightly check of file assets no search returns (see *Upgrading to v2.7*) also refreshes the ones DataXray still has: their attributes, and their links to labels, extractors and annotators. When a label is removed from a file in DataXray and that takes the file out of its only search, the rerun sets it to **Not in any search** and that night its link to the label becomes **formerly groups**. Before v2.9 the link stayed as it was. The check now reads full results, 25 per request like a rerun, so it sends more requests than before: about 80 for 2,000 such files.

## Upgrading to v2.8.1

Re-import the workflows. Nothing else is needed: the **DataXray Extracted Values** table now has borders, cell padding and fixed column widths, and long values wrap inside their cell. A file asset's table gets the new look the next time a sync refreshes it (its search's rerun, or the nightly sync).

## Upgrading to v2.8

Re-import the workflows. Nothing else is needed: v2.8 adds one optional feature, extractor values on file assets, which is off until an admin sets **Configure DataXray Workflows**' new **Sync extractor values to file assets (true/false)** variable to `true` and runs it. See [Optional: extractor values on file assets](file-asset-lifecycle.md#optional-extractor-values-on-file-assets).

## Upgrading to v2.7

Re-import the workflows, then **run Configure DataXray Workflows once** as an admin. It creates the **DataXray File Name** attribute type and adds it to the **DataXray File** asset type, and renames the **Unstructured Data Query** asset type to **DataXray Sync Filter** (only if it still has that name). Until it has run, **Rerun DataXray Search** refuses to start with a message saying so. From v2.7 a sync no longer renames existing file assets: the asset name is set from DataXray's filename when the asset is created and can then be changed in Collibra, and DataXray's current filename is kept in **DataXray File Name**.

v2.7 also adds the **Not in DataXray** status (Configure creates it and adds it to the **DataXray File** asset type) and a nightly check that uses it. **Sync DataXray Files (Nightly)** now has an **Edge HTTP connection name (DataXray)** setting of its own (default `data-xray`): check it after importing. Every night, after the reruns and the orphan sweep, it asks DataXray about each file asset that is **Not in any search**, by its DataXray Datasource ID and Object ID. A file DataXray no longer has, because the file or its whole datasource was deleted there, gets **Not in DataXray**. A Not in DataXray file that DataXray has again goes back to Not in any search. A status a person set is never changed. File assets that were already Not in any search before the upgrade carry no object ID and are not checked. See *How are file assets orphaned?* in the file asset lifecycle guide.

## Upgrading to v2.6

Re-import the workflows, then **run Configure DataXray Workflows once** as an admin. It creates the **DataXray Datasource ID** and **DataXray Object ID** attribute types and adds them to the **DataXray File** asset type; until it has run, **Rerun DataXray Search** refuses to start with a message saying so. Every sync from then on stores both on the file assets it writes, and uses them to recognise a file that DataXray has given a new id (see *What counts as the same file?* in the file asset lifecycle guide). Rerun your searches once (or let the nightly sync run) before you next drop a datasource's data from DataXray's index, so that assets imported by earlier releases have them too.

## Upgrading to v2.4

Re-import all six workflows (in place; the connection name, other variables and run permissions are kept), then **run Configure DataXray Workflows once** as an admin. It creates the **Not in any search** status and the **formerly returns** and **formerly groups** relation types, and adds them to the asset type assignments. Until it has run, **Rerun DataXray Search** refuses to start with a message saying so, and the nightly file sync skips its orphan sweep (logged in `dgc.log`). If Configure reports that it left an assignment alone because it has hand-tuned rules, the new relations still work but do not show on that asset type's page; add them in **Settings > Operating model > Asset types > Assignments**. The first nightly file sync after the upgrade moves file assets that earlier releases set to **Obsolete** because no search returned them to **Not in any search**.

## Limits specific to the Edge edition

- **Response size**: Collibra caps an External API response at **100 KB**. A page of 25 results is typically 30–40 KB, but rows grow with the number of annotators and extractors that match a file. When Collibra refuses a page as too large, the workflow asks DataXray for fewer results per page and carries on (a warning in `dgc.log` records the new size), so searches, imports and reruns still complete, only with more round trips. If that happens often, lower **DataXray results per request** to save the extra requests. A file whose result alone exceeds 100 KB is **skipped**: the import or rerun carries on without it, counts it as *failed* in its summary, and `dgc.log` names its DataXray file id. A rerun never sets a skipped file to *Not in any search*.
- **Large annotator catalogues**: the classification sync fetches the complete annotator list in one request when it fits (roughly up to 200 annotators). Beyond that it falls back to the annotators that currently have findings, fetching each unknown one individually (about one second each, once), and it then **never retires annotators** — a deleted annotator stays *Candidate* in Collibra until the catalogue fits again or it is retired by hand. Labels are always synced completely. Extractors usually are too, but if DataXray's extractor list by itself exceeds the 100 KB limit the sync **skips it for that run** — extractors are then neither updated nor retired, and the sync result reports the skip (fetching extractors in smaller pieces so they sync anyway is planned). The sync result also reports when the annotator fallback was used.
- **Results per query**: DataXray pages results with an offset and cannot go past its `max_result_window` (10,000 rows by default, 30,000 on some installations). A search matching more files than that can be previewed but not imported; narrow it (add a label or annotator) or split it per datasource. Independently of DataXray's setting, no search imports more than 10,000 files (as in the on-prem edition).
- **Latency**: each request through Edge takes roughly one second. Importing 5,000 files is ~100 requests, a couple of minutes.
- **Results file**: like the on-prem edition, a search attaches its full result set to the query asset as a ZIP'd CSV (`<search>-results.zip`, one row per file: datasource and path). Through Edge it is collected after the preview, 100 files per request, so a search matching 5,000 files takes about 50 more requests. A search matching more than 10,000 files (or more than DataXray's `max_result_window`) gets no results file, and the results task says so; importing is not affected. If the file could not be built (for example DataXray stopped answering part-way), the search still completes and the results task says the file is missing. A file whose result alone was too large to send through Edge is left out of the CSV and named in `dgc.log`.

## Which version is installed?

Every workflow states the release it came from, as *DataXray workflows vX.Y.Z (onprem)* or *(cloud-edge)*:

- at the end of its description on its overview page (Settings → Workflows → Definitions → select the workflow), also returned by the REST API (`GET /rest/2.0/workflowDefinitions/<id>`);
- in small print at the bottom of its result, summary and failure tasks;
- in the first `dgc.log` line of every run, and on the log line of any request that finally failed.

Check all six after an upgrade: a workflow that was not re-imported still shows its old version. (Workflows imported before v2.3.0 show no version.)

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| The **Sync extractor values to file assets** setting can't be found. | It belongs to **Configure DataXray Workflows**, not Search or Rerun; or you lack workflow administration; or Configure was imported before v2.8. | Settings → Workflows → Definitions → **Configure DataXray Workflows** → Variables, as a Sysadmin or **DataXray Admin**. Re-import Configure if the variable is not there. |
| The workflow instance shows an **error** right after starting and never reaches a task. | The **connection name** does not match an HTTP connection on any Edge site (Collibra rejects the External API task before sending it). | Correct the variable, cancel the errored instance (Settings → Workflows → Instances), start again. |
| Task **Search Failed** / **Sync Failed** with *Edge request failed* or *HTTP 401/403*. | The Edge site cannot reach DataXray, or the connection's credentials are wrong or the account lacks permissions. | Test the connection in Settings → Edge; check the Edge host's network path; check the DataXray account. |
| A rerun was started but nothing happened. | Every manual rerun waits for its **Rerun Options** task (v2.10). | Open it from your task list and click **Send**. |
| **Rerun Summary** right after starting a rerun, saying *Could not reach DataXray to rerun …* | The count request before the Rerun Options task failed three times: the Edge site cannot reach DataXray. | As for *Edge request failed* above, then rerun. |
| *… is not visible to DataXray through this connection …* | The classification was synced with a different DataXray account (another organisational unit) or its DataXray ID is stale. | Run **Sync DataXray Classifications** through this connection, then search again. |
| `dgc.log` shows *HTTP server error: status 500* for the External API task, and a search or rerun was retried with fewer results per request. | Collibra refused a DataXray response that was too large for it and reported this as an HTTP 500 with no body (DataXray itself answered normally). From v2.3.0 the workflow treats it like any oversized page and carries on with fewer results per request. | Nothing, unless it happens on every run: then lower **DataXray results per request** to save the extra requests. |
| Task **Search Failed**, or a rerun aborted, with *Even a one-file request to DataXray failed … not a response-size problem*. | Even the smallest possible request failed, so DataXray or the Edge connection is unavailable. | Check that DataXray is up and test the HTTP connection in Settings → Edge; run the search again later. |
| An import or rerun summary counts *failed* files, and `dgc.log` has *skipped result N (DataXray file …) — on its own it is larger than Collibra allows* | That file's search result alone exceeds 100 KB, so Collibra cannot receive it through Edge. It is skipped; everything else is imported. An existing asset for it is left as it was and does not get *Not in any search*. | Contact Ohalo support with the file id from the log. |
| *Cannot search: … was deleted in DataXray (its Collibra asset is retired).* | A classification picked in the form was deleted in DataXray; the sync marked its Collibra asset Obsolete, but the pickers still offer it (they cannot filter by status). | Remove it from the search. |
| *Cannot search: … has no DataXray Index ID in Collibra.* | The classification has no numeric index id yet: the classification sync has not run through Edge, or the standalone script ran without `--stamp-index-ids`. | Run **Sync DataXray Classifications**, or re-run the standalone script with `--stamp-index-ids` (it updates the existing assets in place), then search again. |
| A rerun stops with *This instance is missing the status 'Not in any search' …* | The workflows were upgraded to v2.4 but Configure has not been re-run. | Run **Configure DataXray Workflows** once (see *Upgrading to v2.4*). |
| Nightly jobs do nothing. | The connection name is unset on **Sync DataXray Classification (Nightly)** or on **Search DataXray** (they skip cleanly and log why). **Sync DataXray Files (Nightly)** starts headless reruns, which use the connection set on Search DataXray (v2.11; before, on Rerun DataXray Search); its own connection setting is only used for the check that sets *Not in DataXray*. | Set the variable on all three workflows. |
| Saving the settings of **Rerun DataXray Search** fails (`workflowWrongRoles` in `dgc.log`). | Releases before v2.11 kept the rerun's connection on its own settings page, which Collibra refuses to save once Configure has set who may run it. | Import v2.11: the rerun then uses Search DataXray's settings. |
| `dgc.log` shows `workflowHttpTaskNoConnectionFound` with `connectionName = …`. | No HTTP connection with that name exists on this instance's Edge sites — typically after moving to another Collibra instance or Edge site. | Create the connection (Step 1), or set the existing connection's name on the workflows (Step 4). |

Full detail for every run is written to Collibra's `dgc.log` (ask Collibra support for access on Cloud).
