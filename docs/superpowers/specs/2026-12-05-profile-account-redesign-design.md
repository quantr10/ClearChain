# Profile and account redesign

**Date:** 2026-12-05 · **Branch:** `ui/profile` · **Status:** draft, waiting for approval

Covers the screens about an organization's own account and other organizations' profiles, in the Android app
(`Mobile/`), for every role:

- the Profile tab
- Account details, viewing and editing
- the public profile (Organization profile)
- changing the password, which becomes a screen of its own
- the log-out and delete-account dialogs

Before screenshots are in `D:\ClearChain-screens\before`: `5-admin` 09–10, `2-grocery` 10–11, `3-ngo` 14–15 and
`4-shared` 06 and 12–14. They predate `a61a25e`, which put Profile on the brand frame, so the Profile tab already
looks different from `10-profile`. The approved mockups are in `2026-12-05-profile-account-redesign/` next to this
file. They open in a plain browser (they load Google Fonts and Material Icons):

- `approaches.html`: option A was chosen
- `profile-details.html`: the Profile tab and Account details
- `public-password.html`: the public profile, and option B for Change password (its own screen)
- `dialogs.html`: Log out, Delete account and the Change password screen

Where a mockup and this document differ, this document wins. The known differences:

- **Profile's menu rows** use the icon tile that Settings' rows use, so the two menus look the same.
  `profile-details.html` draws a bare icon.
- **"Help & FAQ"** keeps its current wording. The mockups say "Help and FAQ".
- **The rating line** reads "3.7 · 3 reviews" everywhere. `approaches.html` says "3 reviews from NGOs".
- **Option A in `approaches.html`** draws an older Profile; `profile-details.html` is the approved one.

## Intent

The user accepted this account of what each screen is for:

- **The Profile tab is a place people pass through.** They come to change their photo, reach Account details,
  Analytics, Help or Settings, or log out. It is visited rarely, so it should be short and easy to scan, with the
  account actions that can't be undone set apart.
- **Account details is what other organizations see about you, and where you correct it.** A grocery's address,
  hours and pickup instructions are how an NGO finds its door, so checking and fixing them quickly matters most.
- **The public profile is for sizing up another organization and reaching it.** An NGO checks a grocery's rating,
  where and when to collect, and what else it offers. A grocery checks an NGO's record and who to call. An admin
  opens it from Verify and Stats to see who they're dealing with.
- **The dialogs:** log out in two taps; change the password without fighting the form; delete only knowing what goes.

Today each part fails somewhere. These come from reading the code and the screenshots; none was reproduced on a
device beyond the screenshots.

- **The empty band (finding 8).** `ProfileSummaryCard` has a fixed 148dp height with its content pinned to the
  bottom. Account details and the public profile both use it, so both open with an empty band, and a long name at
  large text can clip.
- **Profile is two screens of separate cards.** Seven `DashboardActionCard`s, with Delete Account as heavy as
  Settings and right under Log out. The avatar is a role icon in a rounded tile, while every other screen shows the
  organization's initial in a circle. Without a picture, the icon's label is built from the enum name, so Vietnamese
  reads "Tổ chức grocery". The camera badge is a second button with the same name as the avatar.
- **Account details hides and repeats.** The address is cut to one line. "Team Members" repeats the contact person
  and shows an "Invite Team Member · Coming soon" row that does nothing. Back in edit mode drops the edits without
  asking. Save and Cancel sit at the end of a long form.
- **Pickup instructions are write-only.** A grocery enters them in onboarding and Account details, but
  `GET /organizations/{id}/public` leaves them out and no other screen shows them, so no NGO ever reads them.
- **The public profile misleads.** Only groceries are rated (`GetPublicProfile` counts reviews for groceries
  only), yet NGO and admin profiles say "No pickup reviews yet", which can never change. Verification shows only as
  a tick when verified, so an admin opening a pending organization from Verify sees nothing. "Joined since" sits
  among the stats, which use hard-coded colours.
- **Change password fights the user.** It is a dialog with three password fields that doesn't fit above the keyboard
  on a 360×640 phone. The rules are only told one at a time, after pressing Change. A wrong current password closes
  the dialog (`DismissWhenFinished` fires on failure too), loses all three fields, and shows `e.message` of the
  `HttpException`, "HTTP 400 …", rather than the server's message.
- **Delete account loses input and says the wrong things.** A wrong password closes the dialog the same way. The
  warning is one long paragraph that mentions listings and requests to every role, including admins.
- **Snackbars wait.** `ProfileScreen`, `AccountDetailScreen` and `PublicProfileScreen` are in the `TODO.md` entry
  *Snackbars hold up the next event*.

## Goals

- **Fix finding 8:** the organization header grows with its content on Account details and the public profile, with
  no empty band at any text size.
- **Profile fits on about one screen:** the menu in grouped cards, Delete account set apart at the end.
- **One profile page, two viewers:** Account details shows your organization the way others see it, plus Edit; the
  public profile is the same page seen from outside.
- **NGOs read a grocery's pickup instructions** on its public profile.
- **No input is lost by mistake:** a wrong password keeps its form open with the error under the field; leaving an
  edited form asks first.
- **Say what's true for the viewer's role:** ratings only for groceries, Delete account's consequences per role, the
  real verification status.
- **Close the snackbar `TODO.md` entry** for these three screens.
- **Work everywhere:** light and dark, English and Vietnamese (about 30% longer), a 720×1280 (360×640dp) screen, and
  font scales up to 200%.
- **Screen-reader labels say what each control does.**

## Non-goals

- **Settings and Help** keep their screens. Settings may move onto the shared menu row (see *Shared pieces*), with no
  visible change.
- **The two logout entries in `TODO.md`** (*Logout shouldn't need an access token*, *A sign-out can still end on
  "session expired"*). They are server and data-layer fixes.
- **Signing out other devices after a password change.** The server doesn't revoke sessions; that's server work.
- **Who may delete an account.** Admins keep Delete account, as today.
- **Ratings for NGOs.** The server rates groceries only.
- **Team members and invitations.** The placeholder row goes; there is no feature behind it.
- **The edit form's rules.** `validateProfileInputs` stays as it is, including requiring an address and hours from
  admins.
- **Units in "More from this store".** Its `ListingCard`s keep showing the stored unit, as the `TODO.md` entry
  *Units are shown as stored* says.
- **Server text.** Other API errors stay in English; only the two wrong-password messages are translated.
- **The photo picker.** `PhotoPickerDialog` and the upload flow stay as they are.

## Anti-goals

The work fails, even if it looks right, if any of these happen:

- **Input is lost silently:** Back from the edit form or the Change password screen with changes, or a wrong password
  closing its form.
- **An account is deleted without the password**, or the dialog can be dismissed while the deletion runs.
- **Anyone sees "HTTP 400"** or another exception's text on these screens.
- **The public profile shows another organization's blanks:** an empty row, "Not set", a rating line for an NGO or
  admin, or pickup instructions for anything but a grocery.
- **The header clips or leaves an empty band**, in Vietnamese or at 200%.
- **Navigation breaks.** Watch:
  - Profile → each row → Back
  - Profile → Change password → Back with and without input; a successful change → Profile with its message
  - Log out → Login; Delete account → Login with the toast
  - every way into the public profile: listing details' store, request details' Pickup card, item details' store,
    Verify, Stats, and the inbox's `organization` target
  - "More from this store" → listing details → Back
  - Account details → Edit → Back (with and without changes) → Profile
- **Other screens change**, beyond Settings moving onto the shared row with no visible difference.
- **dp, colour or alpha literals remain** in the changed files.

## Approaches

Three ways of fitting the screens together were drawn (`approaches.html`):

- **A. One profile page, two viewers (chosen).** Profile becomes a short grouped menu. Account details shows the
  organization as others see it, with a pencil to edit. The public profile is the same page from outside, with
  contact actions, Impact and "More from this store". The routes stay, plus one for Change password. Chosen because
  what an organization checks about itself is exactly what others see, and the menu tab stays short.
- **B. Profile is your page.** Your details on the Profile tab under the hero, menu below, and Account details as
  only the edit form. One tap fewer to see yourself, but the tab gets long, Log out falls two screens down, and the
  menu tab doubles as a details page.
- **C. Tidy each screen.** Keep the layouts, fix the summary card, move to tokens and strings. Smallest change, but
  Profile stays two screens of cards, and the two profile pages stay two copies that drift apart.

Two further choices were made with the user:

- **Change password becomes its own screen** rather than staying a dialog (`public-password.html`). On a 360×640
  phone the keyboard leaves the dialog room for about two fields, and at 200% its buttons sit under the keyboard.
  Making the dialog scroll would have meant changing `ConfirmDialog` for every dialog in the app.
- **Pickup instructions are shown to NGOs** on the public profile, rather than labelled private or hidden.

## Changes beyond the UI

The user approved these, and only these:

- **Wrong-password errors stay in the form.** `ProfileState` gains one error field for the change-password form and
  one for the delete dialog. `ProfileViewModel` sets them on an `HttpException` with code 400, to translated
  strings ("Current password is incorrect", "Incorrect password"); typing in the field clears them, through a small
  event each. A change-password failure of any other kind keeps today's snackbar, with
  `ApiErrorUtils.messageOr` instead of `e.message`. A delete failure of any other kind goes in the dialog's error
  too, because a snackbar would sit under the dialog's scrim.
- **Success of a password change is told to the screen.** `ProfileViewModel` sends `UiEvent.NavigateUp` instead of
  the success snackbar; the Change password screen navigates up and posts "Password changed" to `LandingMessages`.
- **The delete dialog stays open until the account is gone.** `DismissWhenFinished(isDeletingAccount)` goes; on
  success the screen already navigates to Login.
- **A Change password route,** `Screen.ChangePassword` (`change_password`), `SystemBarInsets.StatusBar`, no bottom
  bar. Profile gets `onNavigateToChangePassword`. Account details' route moves to `SystemBarInsets.StatusBar`,
  because its edit form now has a `BottomActionBar`.
- **Pickup instructions in the public profile.** `OrganizationsController.GetPublicProfile` adds
  `pickupInstructions = org.PickupInstructions`, and `PublicProfileData` adds `val pickupInstructions: String? = null`.
  The public profile isn't cached in Room, and no domain model carries it, so the change stops there.

## The screens

### Profile tab (`profile-details.html`, first row)

- **Hero** (`BrandHeader.Hero`, as now): the avatar, the name and two badges.
  - The avatar is an `AvatarImage` circle of `ProfileAvatarSize`: the picture, or the initial in `OnBrandGradient`
    on `OnBrandGradient` at `Alpha.LogoDisc`, ringed in `OnBrandGradient` (`AvatarRingWidth`). The camera disc
    hangs off its corner as today, but is drawn inside the one button, announced "Change profile photo". The upload
    spinner covers the avatar as today.
  - The name wraps and is centred. The badges are the role and the verification status, as today.
- **Menu,** on the sheet, in grouped cards with dividers between rows (see *Shared pieces*):
  1. Account details ("What other organizations see"), Analytics ("Your pickups and impact"). Admins have no
     Analytics row.
  2. Settings ("Theme, language and notifications"), Help & FAQ.
  3. Change password, Log out. Log out's icon and title are `error`, with no chevron, since it opens a dialog.
  4. After a wider gap, alone: Delete account ("Close it for good"), in `error`.
- Each row is one button named by its title. A row that opens a screen has a chevron.

### Account details, viewing (`profile-details.html`, second row, first phone)

- **Title row:** back, "Account details", and a pencil (`ClearChainActionIconButton`, "Edit account details").
- **The organization page** (see *Shared pieces*), as the owner sees it:
  - **Header card:** avatar, name, the role and verification badges through `BadgeBesideOrBelow`, the rating line
    for a grocery only, and "Joined Oct 7, 2026" (`DateTimeUtils.formatDate` of `createdAt`).
  - **About:** the description.
  - **Location and hours:** the address in full (street up to its first comma, city, state, ZIP, as now), wrapping,
    opens directions; the hours as stored; for a grocery, the pickup instructions.
  - **Contact:** the contact person ("AB Tran · contact person", groceries and NGOs only, as the edit form), the
    email (sends an email), the phone (calls).
- On the owner's page an empty value shows "Not set" in `on-surface-variant` and isn't clickable. An empty About
  shows "Not set" too.
- The header's avatar here isn't clickable and isn't read; the photo is changed from Profile's hero.

### Account details, editing (`profile-details.html`, second row, second and third phones)

- The pencil swaps the page for the form on the same screen (`isEditing`, as now). The title becomes "Edit account
  details"; the pencil goes.
- **Fields** in `FieldCard`s, in the view's order: Organization name, Description (optional); Street address
  (`AddressSuggestionField`), City, State and ZIP, Opening and closing hours, Pickup instructions (grocery,
  optional); Contact person (grocery and NGO), Email, Phone. Each keeps today's field, icon, keyboard and error.
- **The email note:** while the email differs from the saved one, a line under it says "You'll need to confirm the
  new address before you can sign in with it." The snackbar after saving stays.
- **Save** is a `ClearChainButton` "Save changes" in a `BottomActionBar`, with `FixFieldsLine` above it ("Fix 1
  field to save", a new plural). It stays enabled; a press with problems lets the ViewModel mark the fields, and the
  form scrolls to the first marked one. Cancel goes; Back does its job.
- **Back** (title row or system) with changes asks through `ConfirmDialog`: "Discard changes?", "Your edits to your
  account details won't be saved.", Keep editing / Discard. Without changes it returns to the view. "Changes" means
  any edit field differs from what `startEdit` filled it with; the screen can work that out from `ProfileState`.
- While saving, fields and Back are disabled, as now.

### Public profile (`public-password.html`, first row)

- **Title row:** back and "Organization profile".
- **The organization page**, as others see it. A field with no value is left out, and a section with nothing in it
  goes. Order: header, About, Location and hours, Contact, Impact, "More from this store".
  - **Header:** as on Account details. The verification badge shows the real status from `verificationStatus`:
    Verified, Pending review or Rejected, with the matching `StatusColors` pair and icon. A grocery with no reviews
    shows "No reviews yet" with an outline star; NGOs and admins have no rating line.
  - **Location and hours:** includes the grocery's pickup instructions when there are any.
  - **Impact** (groceries and NGOs only): three figure tiles in an `EqualOrStackedRow`, so they stack when one
    doesn't fit: pickups completed (`completedPickups`), food in kg (`foodSaved`, captioned "food given" for a
    grocery, "food distributed" for an NGO), and meals (`mealsEstimate`). Captions are plurals. Each tile is read as
    one phrase ("12 pickups completed"). With no completed pickups the section shows one line, "No completed pickups
    yet", instead of zeros.
  - **More from this store:** today's horizontal row of `ListingCard`s, `SimilarCardWidth` wide.
- Pull to refresh, loading and error stay as now.

### Change password (`dialogs.html`, last phone; `public-password.html`, option B)

- Opened from Profile's row. `Scaffold(contentWindowInsets = KeyboardOrNavigationBar)`, `ScreenTitleRow` "Change
  password", fields in `FieldCard`s, and a `BottomActionBar` with `FixFieldsLine` and "Change password" (lock icon,
  spinning while the call runs).
- **Fields:** Current password, New password, Confirm new password, each a password `ClearChainTextField` with its
  show/hide toggle. Next moves down; Done on the last submits.
- **Rules** under New password, ticking as it's typed: "At least 8 characters", "An uppercase and a lowercase
  letter", "A number" (the server's rule in `ChangePasswordRequest`). Each line is read with its state ("met", "not
  met"). They are checked in the screen, as the dialog checks them today.
- **A press with problems:** an empty current password, a new one that breaks a rule ("Meet all three rules"), or a
  confirmation that doesn't match (`error_passwords_dont_match`) each mark their field; `FixFieldsLine` counts them
  and the form scrolls to the first.
- **The server's answer:** a wrong current password shows under that field, scrolls to it, and counts in
  `FixFieldsLine` until the field changes; any other failure is a snackbar; success returns to Profile, which shows
  "Password changed".
- **Back with any input** asks "Discard changes?", "Your new password won't be saved.", Keep editing / Discard.
- While the call runs, fields and Back are disabled.

### Log out (`dialogs.html`, first phone)

- `ConfirmDialog`, destructive, logout icon: "Log out?", "You'll need your email and password to sign in again.",
  Cancel / Log out. The confirm spins until the session ends and nothing can dismiss it meanwhile, as now.

### Delete account (`dialogs.html`, second and third phones)

- `ConfirmDialog`, destructive, `DeleteForever` icon: "Delete your account?", then "This can't be undone." and a list
  of what closing ends, from `PickupRequestService.CloseAccountAsync`:
  - grocery: "Your listings are removed." and "Open requests from NGOs are rejected."
  - NGO: "Your open pickup requests are cancelled, and their food goes back on offer."
  - every role: "You can't sign in again. Completed pickups stay on record."
- A password field, "Enter your password to confirm", with its error under it. "Delete account" is enabled once
  there's a password.
- The dialog's own content scrolls (`verticalScroll` inside its `content`), so large text never pushes the buttons
  off. `ConfirmDialog` itself doesn't change.
- While deleting, nothing can dismiss it, as now.

## Shared pieces

- **The organization page** replaces `ProfileSummaryCard`, which is deleted. One set of composables in
  `presentation/components` draws the header card and the sections for both screens, from one small UI model that
  both `Organization` and `PublicProfileData` map to. It takes whether the viewer owns the page ("Not set" rows and
  no Impact) or not (blanks left out). Builder's call on names and where the model lives.
- **The menu row.** Profile's rows and Settings' rows become one shared component (icon tile, title, optional
  subtitle, optional chevron, a tint for `error`), with the divider, inside a `DashboardSection` with a blank title,
  as Settings does. Settings moves onto it with no visible change. Its literals (`40.dp`, `12.dp`, `20.dp`, `0.5f`)
  become tokens, adding tokens to `Dimens.kt` where none fits, each with its KDoc.
- **`DashboardActionCard`** has no callers left once Profile moves off it, and is deleted.

## Strings

- Every new string goes in `values/strings.xml` and `values-vi/strings.xml`; counts use `<plurals>`: the rating line,
  the Impact captions and the fix-fields line.
- These screens use sentence case: "Change password", "Delete account", "Organization profile", "Location and
  hours". A string these screens no longer use is removed (`section_team_members`, `label_invite_team_member`,
  `label_coming_soon` if nothing else uses it, `label_contact_badge`, `profile_detail_no_reviews`, `cd_org_type`,
  the dialog's `msg_change_password`). Check each for other callers first.
- Vietnamese follows the mockups: "Chi tiết tài khoản", "Hồ sơ tổ chức", "Địa điểm và giờ hoạt động", "Đổi mật
  khẩu", "Xóa tài khoản của bạn?", "Nhập mật khẩu để xác nhận".

## Housekeeping

- **Snackbars:** the three screens' collectors call `launchSnackbar`. Remove them from the `TODO.md` entry.
- **Literals:** every dp, colour and alpha literal in the changed files moves to tokens (`ListGap`, `CardPadding`,
  `DetailIconSize`, `SimilarCardWidth`, `ImpactDividerHeight`, `Alpha.*`…), including Account details' and the
  public profile's `surfaceVariant.copy(alpha = 0.4f)` background, which becomes `background`.
- **CLAUDE.md:** add the organization page and the menu row to *Shell pieces*, Change password and Account details'
  edit form to *Bottom action bars*, both routes to the `StatusBar` list in *System bars*, and Change password to
  *Submitting a form*.

## Left to the builder

- Names and files for the shared organization page, its UI model and the menu row.
- How the edit form scrolls to its first problem (`LazyColumn` indices or `BringIntoViewRequester`).
- The exact token for the figure tiles' number style and the menu's wider gap before Delete account.
- Whether `PublicProfileScreen.kt` splits its ViewModel and state into their own files, as request details did.
- The Change password screen gets its own `ProfileViewModel`, which loads the profile at start as Account details'
  does; whether to avoid that load is the builder's call.
