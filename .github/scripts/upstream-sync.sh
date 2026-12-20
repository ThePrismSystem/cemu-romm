#!/usr/bin/env bash
# Opens a pull request that merges the newest release of Cemu's Android port into android-port, if it
# isn't there yet. The port tags its releases with their version, such as 0.5. Its repository also has
# the tags of Cemu for computers, such as v2.6, which are left out.
#
# Run by .github/workflows/cemu-releases.yml. With DRY_RUN=true it only reports what it would do.
set -euo pipefail

upstream=https://github.com/SSimco/Cemu.git
base="${BASE:-android-port}"
dry_run="${DRY_RUN:-false}"

git fetch --quiet origin "$base"
git fetch --quiet --no-tags "$upstream" '+refs/tags/*:refs/upstream-tags/*'

releases="$(git for-each-ref --format='%(refname:lstrip=2)' refs/upstream-tags |
  grep -E '^[0-9]+\.[0-9]+$' | sort -V)"
if [[ -z "$releases" ]]; then
  echo "No Cemu Android release tags found" >&2
  exit 1
fi

current=""
for release in $(sort -rV <<< "$releases"); do
  if git merge-base --is-ancestor "refs/upstream-tags/$release" "origin/$base"; then
    current="$release"
    break
  fi
done

tag="$(tail -1 <<< "$releases")"
if [[ "$tag" == "$current" ]] || git merge-base --is-ancestor "refs/upstream-tags/$tag" "origin/$base"; then
  echo "$base has Cemu Android ${current:-?}; no newer release"
  exit 0
fi

branch="upstream/$tag"
if git ls-remote --exit-code --heads origin "$branch" > /dev/null; then
  echo "$branch already exists, so its pull request is open or was closed"
  exit 0
fi

git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git checkout --quiet -B "$branch" "origin/$base"
conflicts=""
if ! git merge --quiet --no-edit -m "Merge Cemu Android $tag" "refs/upstream-tags/$tag"; then
  conflicts="$(git diff --name-only --diff-filter=U)"
  git merge --abort
  # The branch is then Cemu's release as is, and the pull request shows the conflicts.
  git checkout --quiet -B "$branch" "refs/upstream-tags/$tag^{commit}"
fi

if [[ "$dry_run" == true ]]; then
  echo "Would push $branch and open a pull request to merge Cemu Android $tag into $base."
  if [[ -n "$conflicts" ]]; then
    printf 'The merge conflicts in:\n%s\n' "$conflicts"
  else
    git diff --stat "origin/$base" HEAD | tail -1
  fi
  exit 0
fi

git push --quiet origin "$branch"

body="Cemu Android $tag is [out](https://github.com/SSimco/Cemu/releases/tag/$tag). This merges it into $base."
if [[ -n "$conflicts" ]]; then
  body+="

The merge conflicts, so this branch is Cemu Android $tag as released. To resolve it:

\`\`\`sh
git fetch origin
git checkout $branch
git merge origin/$base
# fix the conflicts, then
git commit
git push origin $branch
\`\`\`

Conflicting files:

$(sed 's/^/- `/; s/$/`/' <<< "$conflicts")"
else
  body+="

The Android build runs on this branch; its APK is attached to the run."
fi
body+="

After merging and testing it, tag the merge commit \`$tag-romm.1\` to publish a release."

gh pr create --repo "$GITHUB_REPOSITORY" --base "$base" --head "$branch" \
  --title "Merge Cemu Android $tag" --body "$body"

if [[ -z "$conflicts" ]]; then
  gh workflow run android.yml --repo "$GITHUB_REPOSITORY" --ref "$branch"
fi
