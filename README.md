# GaksMC Bağış Efekti (Fabric 1.21.11)

Yayın için bağış modu. Oyuna para gelince ekranda **"<İsim> <miktar> bağış attı"** kartı ve miktara göre efekt çıkar.

| Seviye | Miktar | Efekt |
|---|---|---|
| 0 | < 500.000 | Küçük kart + hafif parıltı |
| I | 500.000 – 1M | Sarı ışınlar, altın parçacıklar |
| II | 1M – 2,5M | Mor, daha fazla efekt, şok dalgaları |
| III | 2,5M – 5M | Kara delik (disk dönüyor, parçacıklar içine çekiliyor) |
| IV | 5M – 10M | Maksimum efekt: gökkuşağı, konfeti, havai fişek |
| V | 10M+ | Nükleer füzeler dünyaya çarpar, mantar bulutu, sonra bağış kartı |

## Komutlar
- `/bagis test <0-5>` : seviyeyi dene
- `/bagis <isim> <miktar>` : elle bağış göster (örn. `/bagis Ahmet 3000000`)
- `/bagis temizle` : kuyruğu ve efekti kapat
- `/bagis yenile` : ayar dosyasını yeniden oku

## Ayarlar
`.minecraft/config/gaksmc-bagis.json`

`patterns` sunucudaki para mesajını yakalayan regex listesidir. `(?<name>...)` ve `(?<amount>...)` gruplarını içermeli.
Varsayılan: `10000 Oyuncu hesabından alındı!` ve `Oyuncu sana 500000 gönderdi`.
Mesaj farklıysa buraya yenisini ekle, oyunda `/bagis yenile` yaz.

## Derleme
GitHub'a yükle -> Actions -> `build` -> Artifacts içinden jar'ı indir.
