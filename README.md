# devops-pipeline-tests

Selenium tests (Java 21, JUnit, headless Chrome) for the
[devops-pipeline](https://github.com/abdulbasit5844/devops-pipeline) employee directory.

20 test cases cover page content, the database health check, adding, validation, search, editing,
deleting and HTML escaping. Each test creates uniquely named data and removes it afterwards.

Run them in the same container that Jenkins uses:

```bash
docker run --rm --network host --shm-size=512m -v "$PWD":/w -w /w \
  markhobson/maven-chrome:jdk-21 mvn -B -DbaseUrl=http://localhost:8200 clean test
```

The image is amd64 only, so Chrome needs an Intel/AMD host such as the EC2 instance.
One line per test is written to `target/test-results.txt`, which Jenkins includes in its email.
