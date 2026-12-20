# Product Decisions

Decisions about what the product does and doesn't do, as opposed to how it is built. Technical decisions are in [design-decisions.md](design-decisions.md).

### PD-01 Overlapping work experience and education are allowed
- **Decision:** A candidate's work experience entries may overlap in time, and so may their education entries. The system does not validate or reject overlaps.
- **Why:** People do hold two jobs at once, study while working, or pursue two courses together. Competitors such as LinkedIn, Naukri and Zoho Recruit allow overlapping entries.
- **Consequence:** More than one entry can be `ON_GOING` at the same time. The accuracy of the dates is the responsibility of whoever enters them.

### PD-02 Education covers higher education only
- **Decision:** Education details hold college and university education. School education is not captured, and there is no need to add it.
- **Why:** Recruiters screen on degrees and institutes; school details rarely affect a hiring decision.
- **Consequence:** `degree_type` has no school-level value. Its values are `diploma`, `bachelor`, `master` and `doctorate`.

### PD-03 Email and mobile number can't be changed
- **Decision:** A candidate's email and mobile number are fixed once the candidate is created.
- **Why:** The email is the candidate's identity in the system.
- **Consequence:** Correcting a typo means deleting the candidate and creating them again.

### PD-04 One candidate per email
- **Decision:** Two candidates can't share an email. Email is the only duplicate check.
- **Consequence:** The same person can still be added twice with two different emails. National-identity onboarding (see Future items) is the planned answer.

### PD-05 Deleting a candidate is permanent
- **Decision:** Deleting a candidate removes them for good, along with their skills, work experience and education. There is no recycle bin or restore.
- **Consequence:** A candidate deleted by mistake has to be entered again.

### PD-06 Skills come from a fixed system list
- **Decision:** Candidates pick skills from a list maintained by the system. A skill that isn't in the list can't be added.
- **Why:** One spelling per skill, so a search for a skill finds every candidate who has it.
- **Consequence:** New skills are added by the system's maintainers, not by users.

### PD-07 Limits on a candidate's profile
- **Decision:** A candidate can have at most 15 skills, 50 work experience entries and 50 education entries.
- **Why:** The limits start small and can be raised after scalability checks.

### PD-08 Work and education periods are month and year
- **Decision:** The start and end of a job or course are recorded as a month and a year. An exact day can't be entered.
- **Why:** This is how people state employment and education on a resume.

### PD-09 The status of each entry is stated explicitly
- **Decision:** Every work experience and education entry says whether it is ongoing or completed. The system doesn't work this out from the dates.
- **Consequence:** An ongoing entry has no end period, and a completed entry must have one. An entry that breaks this rule is rejected.

### PD-10 Current title, company and total experience are entered directly
- **Decision:** A candidate's current title, current company and total experience are entered as their own fields. They are not calculated from the work experience entries.
- **Why:** Overlapping jobs and gaps make a calculated total ambiguous.
- **Consequence:** These fields and the work experience entries can disagree, and keeping them consistent is up to whoever enters them.

### PD-11 CTC is stored exactly as entered
- **Decision:** Current and expected CTC are kept as the amount, currency and period that were entered. The system does no currency or period conversion. The UI uses only the data centre's local currency; the API accepts any currency.
- **Why:** Exchange rates change daily, so converted amounts would go stale.
- **Consequence:** A CTC filter compares amounts as they were entered. To include candidates who quoted a monthly figure, the filter must say so.

### PD-12 LinkedIn is the only profile link
- **Decision:** A candidate can have one profile link, and it must be a LinkedIn address (`https://www.linkedin.com/…`). Any LinkedIn page is accepted, not only personal profiles.

### PD-13 Candidate status
- **Decision:** A candidate is active, placed or blacklisted. New candidates start as active.

### PD-14 Most recently modified candidates come first
- **Decision:** Candidate lists show the most recently modified candidates first. A change to a candidate's work experience or education counts as a modification of the candidate.

### PD-15 Times are shown in the data centre's time zone
- **Decision:** Created and modified times are shown in the time zone of the data centre that serves the account, for example India time for an India data centre.

## Out of scope

- **Photo upload.** The system stores a reference to a candidate's photo. Uploading the image is not part of this version.
- **School education.** See PD-02.

## Future product items

1. **Approval flow for profile photos.** Whenever a candidate's photo is added or changed, it goes through an approval step before it is shown, as Naukri does, to check it is a suitable professional photo.
2. **National-identity-based onboarding.** Verify each candidate against a national identity, such as Aadhaar for candidates in India, so the same person can't be onboarded again with a different email and mobile number.
