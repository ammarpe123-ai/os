# OS 4.0 Private Media Vault — Security Design and Threat Model

## 1. What the vault is

The Private Media Vault stores user-selected video files encrypted with **AES-256-GCM**
inside app-private storage (`filesDir/vault`). Playback decrypts on demand through a Media3
`DataSource`; plaintext is never written to disk.

## 2. Cryptographic construction

### 2.1 Key management

- One AES-256 key lives in **Android Keystore** under alias `os.vault.master`.
- KeyGenParameterSpec: `PURPOSE_ENCRYPT | PURPOSE_DECRYPT`, block mode `GCM`, padding
  `NoPadding`, `setRandomizedEncryptionRequired(true)`, no user authentication required
  (so background playback works), `setKeySize(256)`.
- The key never leaves the Keystore. The app cannot export it.
- If the device has no usable Keystore (should not happen on API 26+), the vault reports
  **unavailable** instead of falling back to a weaker key.

### 2.2 Container format (version 1)

```
Offset  Size  Field
0       8     magic "OSVLT4\0\0"
8       2     version = 1 (u16 BE)
10      4     chunkSize (u32 BE, plaintext bytes, 4 KiB..8 MiB)
14      8     plaintextLength (u64 BE)
22      12    baseNonce (random)
34      16    fileId (random)
50      16    headerTag = GCM tag over bytes [0,50), AAD = "OSVLT4-header"
66      ...   chunks
```

Each chunk is `AES-GCM(plaintextChunk, key, nonce, aad)` where:

- `nonce = baseNonce XOR (chunkIndex as 64-bit big-endian, applied to the last 8 bytes)`.
  A random base nonce plus a unique per-chunk counter guarantees nonce uniqueness for the
  lifetime of the file. The base nonce is fresh for every file.
- The header tag uses `baseNonce XOR 0xFFFFFFFFFFFFFFFF` (chunk index -1). Chunk indices are
  non-negative, so the header nonce is disjoint from every chunk nonce, including chunk 0.
  A unit test asserts this separation.
- `aad = fileId (16 bytes) || chunkIndex (u64 BE)`.

The header tag authenticates the header (including `plaintextLength`). The AAD binds each
ciphertext to its file identity **and** its position, so chunk reordering, truncation,
cross-file splicing and header tampering all fail authentication. Truncation is caught twice:
the header tag protects the expected length, and the reader checks the exact file length
against `header + plaintextLength + chunkCount*16`.

### 2.3 Random access

Because GCM is per-chunk, the DataSource can decrypt any chunk independently. Seek maps a
plaintext offset to `(chunkIndex, intraChunkOffset)` and decrypts only the needed chunk.
This is what allows seeking without a plaintext temp file.

### 2.4 Integrity

`VaultRepository.verify()` decrypts every chunk and compares the reconstructed length with
the header. `import` verifies the ciphertext round-trip before committing metadata.

## 3. Threat model

| Threat | Mitigation |
|---|---|
| Attacker reads app-private files (backup, root, adb) | Content is AES-256-GCM ciphertext; key is in Keystore. |
| Attacker modifies/reorders/truncates ciphertext | Per-chunk AAD + header tag → authentication failure. |
| Attacker swaps chunks between files | AAD includes the header digest. |
| Attacker replays an old version of a file | Header tag authenticates plaintext length; a whole-file rollback is out of scope (no monotonic counter). |
| Malicious app reads vault via Media3 | Vault DataSource is app-internal; no exported provider or service. |
| User backs up the device | `allowBackup=false`; vault blobs are not in the Studio backup export. |
| Screen capture of vault playback | Out of scope for this milestone (FLAG_SECURE not yet applied). |
| Compromised OS / unlocked rooted device | Out of scope; Keystore protects at-rest data only. |
| Side-channel via file size | Plaintext length is visible in the header. Documented residual risk. |

## 4. What is deliberately NOT done

- No DIY cipher, no XOR obfuscation, no Base64 "encryption".
- No password-derived key without a KDF. A user PIN would require PBKDF2/Argon2 and an
  unlock flow; that is **planned**, not shipped.
- No biometric gate yet (would add `androidx.biometric`); the vault is protected at rest,
  not by an app-level lock screen.
- No cloud escrow of keys. Losing the Keystore key means the vault cannot be recovered;
  the UI states this before the first import.

## 5. Verification

- `VaultCryptoTest` (JVM): round-trip, random access, tamper detection, truncation,
  reorder, header tampering, wrong key.
- `VaultRepositoryTest` (JVM, temp dir + software key provider): import/list/export/delete,
  size accounting, integrity failure handling.
- Instrumented `AndroidKeystoreVaultKeyProviderTest` compiles; **device execution unrun**
  in this environment (no emulator/KVM).

## 6. Residual risks

1. Whole-file rollback is not detected (no monotonic version).
2. Plaintext length is observable.
3. Screen capture during playback is not blocked yet.
4. Keystore loss (factory reset, key invalidation) is unrecoverable by design.
