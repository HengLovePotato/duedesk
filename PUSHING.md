# Publishing this repository to GitHub

This repository was created on its own, without a GitHub connection, so its commits use the
placeholder author `Your Name <you@example.com>` and links say `YOUR-USERNAME`. Follow these steps
once to make the history yours and publish it.

> **Why the email matters:** GitHub only counts a commit on your contribution graph when its
> author email is one of the verified emails on your account, or your private
> `ID+username@users.noreply.github.com` address (GitHub → Settings → Emails). Commits pushed with
> `you@example.com` would not show up.

## 1. Set your identity for this repository

```bash
cd duedesk
git config user.name  "Your Real Name"
git config user.email "you@your-github-email.com"     # or ID+username@users.noreply.github.com
```

## 2. Rewrite the author on every commit

```bash
git rebase --root --exec "git commit --amend --reset-author --no-edit"
git tag -fa v0.1.0 -m "Duedesk 0.1.0"      # move the release tag to the rewritten last commit
git log --format="%h %an <%ae> %s" | head  # check the author on a few commits
```

`--reset-author` keeps each commit's message and content but sets you as the author and the
author date to now. To keep the original dates instead, use `git filter-repo --mailmap` (requires
installing `git-filter-repo`).

## 3. Replace the placeholder username

Replace `YOUR-USERNAME` with your GitHub username in `README.md`, `CHANGELOG.md`, `SECURITY.md`,
`docs/TUTORIAL.md` and `.github/ISSUE_TEMPLATE/config.yml`, then commit:

```bash
grep -rl "YOUR-USERNAME" --exclude-dir=node_modules --exclude-dir=.git . \
  | xargs sed -i "s/YOUR-USERNAME/your-username/g"   # on macOS: sed -i ''
git commit -am "docs: point links at my GitHub account"
git tag -fa v0.1.0 -m "Duedesk 0.1.0"
```

## 4. Create the GitHub repository and push

Create an **empty** repository named `duedesk` on GitHub (no README, licence or .gitignore; this
repository already has them). Then:

```bash
git remote add origin https://github.com/your-username/duedesk.git
git push -u origin main --follow-tags
```

Or with the GitHub CLI:

```bash
gh repo create duedesk --public --source . --push \
  --description "A helpdesk for small teams, with SLA clocks that respect your opening hours"
git push origin v0.1.0
```

## 5. Finishing touches

- Add topics such as `helpdesk`, `sla`, `spring-boot`, `react`, `postgresql`, `ticketing`.
- Create a release from the `v0.1.0` tag and paste the 0.1.0 section of `CHANGELOG.md`.
- Check that the **CI** workflow runs green on the Actions tab; the badge in the README turns green
  once it has.

If the GitHub connection is set up for future runs (claude.ai → Settings → Connectors), new apps
are published automatically with the right author.
