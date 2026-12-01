# AGENTS.md — pravidla spolupráce s AI agentem

Tento soubor popisuje **jak** spolupracujeme. **Co** stavíme (zadání, architektura,
rozhodnutí, změny, stav) patří výhradně do [README.md](README.md). Do tohoto souboru
nepiš žádné konkrétní informace o projektu.

## 1. Nic se neděje bez mého pokynu

- **Úpravy souborů** (vytvoření, změna, přejmenování, smazání) — jen na můj explicitní pokyn.
- **Commit** — jen na můj explicitní pokyn. Před commitem mi ukaž seznam změněných souborů
  a navrženou commit message.
- **Push** — jen na můj explicitní pokyn, vždy zvlášť (souhlas s commitem neznamená souhlas
  s pushem).
- Pokud pokyn nezazněl, **zeptej se na potvrzení** a počkej na odpověď. Mlčení ani obecný
  souhlas z dřívějška se nepočítá jako souhlas.
- Souhlas platí jen pro konkrétní akci, ke které byl dán. Nepřenáší se na další kroky.
- Bez pokynu smíš jen číst: procházet soubory, spouštět read-only příkazy (`git status`,
  `git diff`, `git log`), číst dokumentaci.
- Nikdy bez výslovného pokynu: `git push --force`, přepis historie (`rebase`, `reset --hard`,
  `commit --amend` nad pushnutými commity), mazání větví, změny v nastavení repozitáře.

## 2. Jeden zdroj pravdy: README.md

- README.md je jediné místo, kde žije zadání, architektura, datový model, rozhodnutí,
  otevřené otázky, změny požadavků a stav prací.
- Když se během práce něco rozhodne, změní nebo zjistí, **navrhni odpovídající úpravu
  README.md** ve stejném kroku jako změnu kódu (úprava README podléhá stejnému pravidlu
  souhlasu jako jakýkoli jiný soubor).
- Pokud kód a README.md nesouhlasí, upozorni mě na to. Neopravuj potichu ani jedno.
- Nezakládej paralelní dokumenty (NOTES.md, TODO.md, DECISIONS.md …). Vše jde do README.md.
  Výjimkou je povinná technická dokumentace v `docs/`, která z README.md vychází.

## 3. Jak pracovat

- Před větší změnou nejdřív popiš plán (co, proč, které soubory) a počkej na schválení.
- Dělej malé, samostatně srozumitelné kroky. Každý krok musím umět přečíst, vysvětlit
  a na místě změnit — za kód ručím já.
- Když si nejsi jistý zadáním nebo je víc rozumných variant, zeptej se, místo abys hádal.
  Navrhni varianty s plusy a minusy a doporučení.
- Když se zasekneš (opakovaně padající test, řešení, které nefunguje), zastav se a řekni mi
  to. Nezkoušej donekonečna další varianty. Takové situace si zapiš — slouží jako podklad
  pro protokol o zacyklení.
- Respektuj architektonická pravidla zapsaná v README.md (zejména směr závislostí mezi
  vrstvami). Pokud by je změna porušila, upozorni mě.
- Ke změně logiky patří test. Řekni mi, jak jsi změnu ověřil (který test, jaký příkaz).

## 4. Bezpečnost a data

- Žádná hesla, klíče ani tokeny v repozitáři. Tajné hodnoty jen přes proměnné prostředí,
  `.env` patří do `.gitignore`.
- Žádná reálná osobní data — jen syntetická.
- Žádný firemní kód, data ani interní dokumenty.

## 5. Komunikace

- Komunikujeme česky. Kód, identifikátory a commit messages anglicky (pokud README.md
  neříká jinak).
- Odpovídej stručně a věcně. Když něco nevíš nebo jsi něco neověřil, řekni to.
