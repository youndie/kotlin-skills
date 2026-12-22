# Evidence

What the README claims, in a form you can run. The project needs a JDK and Gradle 9.8+.

## A default parameter under `singleOf`

[`koin-default-parameter`](koin-default-parameter): Koin 4.2.2, Ktor 3.6.2. Four tests pin the claim
in the README: `verify()` passes on the broken module, `/health` answers 200, the first
`POST /invites` answers 500, and resolving the type in a test catches it.

```bash
cd evidence/koin-default-parameter && gradle test
```
