# Payment Pipeline

Project Quarkus dengan skema ambil data log pembayaran mentah dari Kafka, melakukan pengecekan dan cleansing data Kalau data yang diterima tidak sesuai yang dinginkan data  dikirim ke  topic `DLQ` lengkap sama metadata-nya sebagai record ,dalam mitigasinya process consume data dari kafka diterima dalam bentuk string bukan object , proses transform data string ke object dilakukan di service untuk mitigasi erorr type data,jika sudah di cleansing simpan di data table `audit` supaya bisa dilacak sebagai report atau proses analytic lanjutan, lalu kirim event yang sudah bersih ke topik lain `processed` supaya bisa integrasi dengan team lain realtime, sebelum dikirim ke topic `processed` metadata di simpan table `outbox` sebagai mitigasi jika kafka publisher down pengiriman ke topic `processed` berjalan sesuai dengan antrian `outbox` . 

## Stack 
- Java 17 + Quarkus 3.30
- Kafka/Redpanda via SmallRye Reactive Messaging merupakan keungulan dari quarkus yang kafkfa friendly, saya menggunakan redpanda karena simple untuk setup service tidak perlu menggunakan broker
- PostgreSQL buat audit + outbox
- Outbox transactional + scheduler dengan exponential backoff jika gagal melakukan publish

## instalasi docker compose
1) jalankan untuk menggunakan docker compose:
```bash
./mvnw package -DskipTests
//dev
docker compose -f docker-compose.dev.yml up --build
```
Port: app `8080`, Kafka `9092`, Postgres `5432`.

## instalasi lokal
2) Atau jalankan manual (infra via compose, app lokal):
```bash
./mvnw package -DskipTests
docker compose up -d 
./mvnw quarkus:dev  
```
Service berjalan di `http://localhost:8080`.

## Alur data
1) Kirim JSON  ke REST api `/api/payments/raw` (atau produser lain bisa langsung produce ke topic) → masuk ke Kafka topik `payment-raw` sebagai String.
2) Consumer `payment-raw` parse string ke object + validasi (wajib: `paymentId`, `userId`, `currency`, `amount > 0`, `createdAt` ISO). Metadata Kafka ikut dicatat.
3) Gagal parse/validasi → produce ke topic `payment-dlq` dengan error + payload yang sudah di-trim agar memudahkan record + metadata. jika `paymentId` duplikat cuma dicatat dilog service.
4) Lolos validasi → dinormalisasi (uppercase, hash user, last4 kartu, hitung fee 1.5% + net) lalu disimpan ke tabel audit (`payment_audit`) raw payload untuk record atau validasi kedepannya.
5) dalam satu transaksi dari audit : data yang sudah dinormalisasi diserialisasi ke JSON, dimasukin ke tabel outbox (`outbox_events`) status READY.
6) Scheduler tiap 5 detik ambil event READY (pakai `FOR UPDATE SKIP LOCKED`) agar antrian bisa berjalan tanpa lock transaksion, kirim ke topik `payment-processed`. Kalau gagal, retry pakai exponential backoff; kalau lewat batas retry → status DEAD.

## Peran topik Kafka
- `payment-raw`: pintu masuk data mentah.
- `payment-processed`: hasil bersih/normalize + fee/net, siap konsumsi downstream.
- `payment-dlq`: parkiran pesan gagal dengan metadata Kafka.

## Peran tabel DB
- `payment_audit`: catatan permanen per payment (PK `payment_id` buat idempoten), simpan hash user hanya contoh jika realtime sebaiknya info user tidak dikirim ke kafka lebih detail, amount/fee/net, status SUCCESS/FAILED, response code, timestamps, last4 kartu, dan raw payload terpotong.
- `outbox_events`: antrean kirim ke `payment-processed` dengan payload JSON, status (READY/SENT/DEAD), retry count, dan jadwal kirim berikutnya.

## Simple Unit Test
Kirim contoh payload:
```bash
curl -X POST http://localhost:8080/api/payments/raw \
  -H "Content-Type: application/json" \
  -d '{ "paymentId":"pay-123", "userId":"user-42", "currency":"usd", "amount":100.50, "cardNumber":"4111111111111111", "channel":"web", "country":"us", "responseCode":"00", "createdAt":"2024-12-19T03:00:00Z" }'
```

## Contoh payload
- Valid code 20 success dan code != 20 failed dihandle di proses transform
```json
{
  "paymentId": "pay-abc-001",
  "userId": "user-777",
  "currency": "usd",
  "amount": 150.25,
  "cardNumber": "4111-1111-1111-1111",
  "channel": "mobile",
  "country": "us",
  "responseCode": "00",
  "createdAt": "2024-12-19T03:00:00Z"
}
```
- Invalid metadata payload(ke DLQ)
```json
{
  "paymentId": "pay-bad-001",
  "userId": null,
  "currency": "usd",
  "amount": -10,
  "createdAt": "not-a-date"
}
```
## Hasil hanya bisa dilakukan dengan versi dev untuk control table dan topic message
- `http://localhost:8080/q/dev-ui/quarkus-agroal/database-view`, monitor table audit dan outbox
- `http://localhost:8080/q/dev-ui/quarkus-kafka-client/topics`, monitor topic message dlq,raw,processd
## Catatan singkat
- Error parse/validasi dikirim ke DLQ dengan metadata (topic/partition/offset/key) + raw payload yang dipotong.
- Audit insert dan outbox insert satu transaksi jika salah satu gagal maka kedua table kena rollback supaya data lebih konsisten; duplikat `paymentId` tidak akan terjadi karena bersifat constraint uniqe sebagai primary key di table audit jika table audit gagal insert outbox juga gagal insert karena satu transaksi.
