# ADR 0003: Wdrożenie na VPS

Status: przyjęte (2026-12-30)

## Kontekst
Użytkownicy mają korzystać z aplikacji zdalnie, także z telefonu. Na start zakładamy mały ruch
i jedną instancję działającą całą dobę.

## Rozważane warianty
Szacunek miesięczny netto z 2026-12-30, bez domeny i modelu AI:

| Wariant | Skład | Koszt |
|---|---|---|
| VPS (Hetzner) | CX33, 4 vCPU, 8 GB, baza na tym samym serwerze, kopie | ok. 11 EUR |
| VPS (Hetzner), droższa seria | CPX32, 4 vCPU, 8 GB, jw. | ok. 37 EUR |
| AWS Fargate (Frankfurt) | 0,5-1 vCPU, 2 GB, RDS PostgreSQL, load balancer | ok. 71-98 USD |

Koszt kopii, logów i sekretów jest oszacowany, pozostałe ceny pochodzą z cenników dostawców.

## Decyzja
VPS z aplikacją i PostgreSQL w Dockerze.

## Konsekwencje
- plus: kilka razy niższy koszt, to samo środowisko w Dockerze lokalnie i na serwerze
- plus: obraz aplikacji można później uruchomić na Fargate
- minus: aktualizacje, kopie zapasowe, monitoring i zabezpieczenie serwera są po naszej stronie
- minus: jeden serwer to jeden punkt awarii
- kopia bazy musi trafiać poza ten serwer, a jej odtworzenie trzeba przetestować
- VPS bez GPU jest za wolny dla modelu 8B, więc model językowy działa poza serwerem
- w dniu sprawdzenia Hetzner oznaczał CX33 jako niedostępny; dostawcę i rozmiar wybierzemy
  tuż przed wdrożeniem, po ponownym sprawdzeniu cen
