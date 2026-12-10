# gitlogbeans

![License](https://img.shields.io/github/license/Chris2011/gitlogbeans.svg)
![Release](https://img.shields.io/github/release/Chris2011/gitlogbeans.svg)
![Contributors](https://img.shields.io/github/contributors/chris2011/gitlogbeans.svg)
![Downloads](https://img.shields.io/github/downloads/chris2011/gitlogbeans/total.svg)

## Description
Show git commit logs in NetBeans

![Git log with commit graph, branches and changed files](./screenshots/git-log-light.png)

Git actions in the context menu, dark look and feel:

![Context menu of a commit](./screenshots/git-log-dark.png)

Double-click a changed file to open it in the NetBeans diff tool:

![Diff of a commit](./screenshots/diff.png)

## Tests

```bash
mvn test -DskipTests=false
```

This includes the E2E tests, which open the real window and therefore need a display.

## Apache NetBeans and JDK Compatibility

JDK >= 17

Apache NetBeans >= 27
  
Plugin is available at https://github.com/Chris2011/gitlogbeans/releases/tag/0.0.1-SNAPSHOT