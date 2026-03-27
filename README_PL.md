# Product Information Aggregator

### Co to za aplikacja?

Ta aplikacja to **Product Aggregator** (Agregator Produktów), który służy do zbierania danych o produktach z kilku różnych systemów (mikrousług) i łączenia ich w jedną spójną odpowiedź dla klienta.

Aplikacja symuluje pobieranie informacji z następujących źródeł:
1.  **Catalog Service**: Podstawowe dane o produkcie (nazwa, opis, marka).
2.  **Pricing Service**: Aktualna cena zależna od rynku i klienta.
3.  **Availability Service**: Informacja o stanach magazynowych.
4.  **Customer Service**: Informacje o segmencie klienta i zniżkach.

### Kluczowe cechy techniczne

1.  **Wirtualne Wątki (Virtual Threads):** Aplikacja wykorzystuje nowość z Javy 21 — wirtualne wątki. Pozwalają one na ogromną skalowalność przy zachowaniu prostego, blokującego modelu programowania. Myślałem o użyciu reactive streams podczas implementacji, ale chciałem użyć nowszego podejścia.
2.  **Równoległość (Concurrency):** Usługa uruchamia zapytania do wszystkich systemów jednocześnie za pomocą `Executors.newVirtualThreadPerTaskExecutor()`.
3.  **Odporność (Resilience):** 
    - **Timeouts:** Każde zapytanie ma zdefiniowany limit czasu.
    - **Dane opcjonalne:** Jeśli serwis cenowy lub dostępności zawiedzie, aplikacja zwraca częściową odpowiedź (`pricingStatus: UNAVAILABLE`) zamiast błędu.
    - **Circuit Breaker & Retry:** Wykorzystanie biblioteki **Resilience4j** do obsługi przejściowych awarii.

---

### Jak uruchomić?

#### Za pomocą Docker Compose (Zalecane)
```bash
docker-compose up --build
```
Aplikacja będzie dostępna pod adresem **http://localhost:8080**.

#### Lokalnie (Maven)
```bash
./mvnw spring-boot:run
```

---

### Przykładowe zapytania

**Zapytanie anonimowe:**
```bash
curl "http://localhost:8080/api/v1/products/P001?market=nl-NL" | jq
```

**Z kontekstem klienta (zniżka 10% dla PREM001):**
```bash
curl "http://localhost:8080/api/v1/products/P001?market=pl-PL&customerId=PREM001" | jq
```

**Obsługiwane parametry:**
*   **Rynki:** `nl-NL`, `de-DE`, `pl-PL`, `fr-FR`, `en-GB`
*   **Produkty:** `P001`, `P002`, `P003`
*   **Klienci:** `CUST001`, `PREM001`, `WORK001`
