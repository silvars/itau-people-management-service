# Prova de bloqueio de merge — repositório descartável

- Executado em (UTC): 2026-12-11T06:34:07Z
- Repositório descartável: `silvars/people-ruleset-proof-20261211063407`
- Ruleset de origem (somente leitura): `silvars/itau-people-management-service` id `29246477`

### Cria o repositório descartável (público)
```
$ gh repo create silvars/people-ruleset-proof-20261211063407 --public --description Descartável: prova de bloqueio de merge (F56-06). Pode apagar. --add-readme
https://github.com/silvars/people-ruleset-proof-20261211063407
(exit 0)
```

## 1. Ruleset copiado da `main` real
```json
{"enforcement":"active","bypass_actors":[],"rules":[{"type":"deletion","checks":[],"strict":null,"approvals":null},{"type":"non_fast_forward","checks":[],"strict":null,"approvals":null},{"type":"pull_request","checks":[],"strict":null,"approvals":0},{"type":"required_status_checks","checks":["build-test","quality","clean-start","mutation","security"],"strict":true,"approvals":null}]}
```

### Cria o ruleset no repositório descartável
```
$ gh api repos/silvars/people-ruleset-proof-20261211063407/rulesets --method POST --input <TMP>/ruleset.json --jq {id,name,enforcement}
{"enforcement":"active","id":29260409,"name":"main-protect-proof"}
(exit 0)
```

Run do push inicial na main: conclusão `success`

## 2. PR com `quality` vermelho (FAIL_QUALITY presente)
PR vermelha: #1

### Checks da PR vermelha
```
$ gh pr checks 1 -R silvars/people-ruleset-proof-20261211063407
quality	fail	10s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729400831/job/149794760021	
SonarCloud Code Analysis	pass	9s	https://sonarcloud.io/dashboard?id=silvars_people-ruleset-proof-20261211063407&pullRequest=1	
build-test	pass	3s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729400831/job/149794760002	
clean-start	pass	3s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729400831/job/149794759910	
mutation	pass	5s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729400831/job/149794759580	
security	pass	3s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729400831/job/149794760000	
(exit 1)
```

### Estado de merge da PR vermelha
```
$ gh pr view 1 -R silvars/people-ruleset-proof-20261211063407 --json mergeStateStatus,mergeable,statusCheckRollup --jq {mergeStateStatus, mergeable, checks: [.statusCheckRollup[] | {name, conclusion}]}
{"checks":[{"conclusion":"SUCCESS","name":"build-test"},{"conclusion":"FAILURE","name":"quality"},{"conclusion":"SUCCESS","name":"mutation"},{"conclusion":"SUCCESS","name":"clean-start"},{"conclusion":"SUCCESS","name":"security"},{"conclusion":"SUCCESS","name":"SonarCloud Code Analysis"}],"mergeStateStatus":"BLOCKED","mergeable":"MERGEABLE"}
(exit 0)
```

### Tentativa de merge da PR vermelha (esperado: recusada)
```
$ gh api repos/silvars/people-ruleset-proof-20261211063407/pulls/1/merge --method PUT -f merge_method=merge
{"message":"Repository rule violations found\n\nRequired status check \"quality\" is failing.\n\n","documentation_url":"https://docs.github.com/rest/pulls/pulls#merge-a-pull-request","status":"405"}gh: Repository rule violations found

Required status check "quality" is failing.

 (HTTP 405)
(exit 1)
```

Estado da PR vermelha após a tentativa: `OPEN` (esperado: OPEN)

## 3. Push direto, force push e deleção da `main` (esperado: recusados)

### Push direto na main
```
$ git push origin main
remote: error: GH013: Repository rule violations found for refs/heads/main.        
remote: Review all repository rules at https://github.com/silvars/people-ruleset-proof-20261211063407/rules?ref=refs%2Fheads%2Fmain        
remote: 
remote: - Changes must be made through a pull request.        
remote: 
remote: - 5 of 5 required status checks are expected.        
remote: 
To https://github.com/silvars/people-ruleset-proof-20261211063407.git
 ! [remote rejected] main -> main (push declined due to repository rule violations)
error: failed to push some refs to 'https://github.com/silvars/people-ruleset-proof-20261211063407.git'
(exit 1)
```

### Force push na main
```
$ git push --force origin main
remote: error: GH013: Repository rule violations found for refs/heads/main.        
remote: Review all repository rules at https://github.com/silvars/people-ruleset-proof-20261211063407/rules?ref=refs%2Fheads%2Fmain        
remote: 
remote: - Changes must be made through a pull request.        
remote: 
remote: - 5 of 5 required status checks are expected.        
remote: 
To https://github.com/silvars/people-ruleset-proof-20261211063407.git
 ! [remote rejected] main -> main (push declined due to repository rule violations)
error: failed to push some refs to 'https://github.com/silvars/people-ruleset-proof-20261211063407.git'
(exit 1)
```

### Deleção da main
```
$ git push origin --delete main
To https://github.com/silvars/people-ruleset-proof-20261211063407.git
 ! [remote rejected] main (refusing to delete the current branch: refs/heads/main)
error: failed to push some refs to 'https://github.com/silvars/people-ruleset-proof-20261211063407.git'
(exit 1)
```

## 4. Controle: PR toda verde (apenas lê o estado; NÃO mergeia)

### Checks da PR verde
```
$ gh pr checks 2 -R silvars/people-ruleset-proof-20261211063407
SonarCloud Code Analysis	pass	6s	https://sonarcloud.io/dashboard?id=silvars_people-ruleset-proof-20261211063407&pullRequest=2	
build-test	pass	3s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729511684/job/149795112105	
clean-start	pass	2s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729511684/job/149795112084	
mutation	pass	4s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729511684/job/149795111902	
quality	pass	11s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729511684/job/149795112132	
security	pass	3s	https://github.com/silvars/people-ruleset-proof-20261211063407/actions/runs/48729511684/job/149795112054	
(exit 0)
```

### Estado de merge da PR verde
```
$ gh pr view 2 -R silvars/people-ruleset-proof-20261211063407 --json mergeStateStatus,mergeable --jq {mergeStateStatus, mergeable}
{"mergeStateStatus":"CLEAN","mergeable":"MERGEABLE"}
(exit 0)
```

## 5. Encerramento

### Arquiva o repositório descartável
```
$ gh repo archive silvars/people-ruleset-proof-20261211063407 --yes
(exit 0)
```

Para apagar: `gh repo delete silvars/people-ruleset-proof-20261211063407 --yes` (exige escopo delete_repo).
**Veredito: merge BLOQUEADO pelo check vermelho.**
