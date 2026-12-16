// Link against the same PlatformCrypto.c and Android archive as the streaming library.
// Only deterministic synthetic ciphertext goes to stdout. Diagnostics go to stderr.
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <openssl/crypto.h>
#include <openssl/rand.h>
#include "PlatformCrypto.h"

// Static Bionic needs room for its thread control block on ARM.
_Alignas(64) _Thread_local unsigned char test_tls;

#define CHECK(stmt) do { if (!(stmt)) { fprintf(stderr, "Failed at line %d: %s\n", __LINE__, #stmt); exit(1); } } while (0)

static void known_answer(void) {
    // AES-128-GCM, zero key, 96-bit zero IV, one all-zero block and no AAD.
    const unsigned char expected[] = {
        0xab,0x6e,0x47,0xd4,0x2c,0xec,0x13,0xbd,0xf5,0x3a,0x67,0xb2,0x12,0x57,0xbd,0xdf,
        0x03,0x88,0xda,0xce,0x60,0xb6,0xa3,0x92,0xf3,0x28,0xc2,0xb9,0x71,0xb2,0xfe,0x78
    };
    unsigned char key[16] = {0}, iv[12] = {0}, input[16] = {0}, out[64];
    int n = 0;
    PPLT_CRYPTO_CONTEXT ctx = PltCreateCryptoContext();
    CHECK(ctx);
    CHECK(PltEncryptMessage(ctx, ALGORITHM_AES_GCM, 0, key, 16, iv, 12, out, 16,
                            input, 16, out + 16, &n));
    CHECK(n == 16 && !memcmp(out, expected, sizeof(expected)));
    PltDestroyCryptoContext(ctx);
}

static void messages(int algorithm, int iv_len, int flags) {
    const int lengths[] = {1, 15, 16, 17, 30, 88, 127, 256, 500, 1079, 1408, 4096};
    const int tag_len = (algorithm == ALGORITHM_AES_GCM) ? 16 : 0;
    unsigned char key[16], iv[16] = {0}, input[4160], wire[4160], output[4160];
    unsigned char* tag = tag_len ? wire : NULL;
    PPLT_CRYPTO_CONTEXT enc = PltCreateCryptoContext(), dec = PltCreateCryptoContext();
    CHECK(enc && dec);
    for (int i = 0; i < 16; ++i) key[i] = (unsigned char)(i * 13 + iv_len);
    for (unsigned int i = 0; i < sizeof(lengths)/sizeof(lengths[0]); ++i) {
        int n = lengths[i], encrypted = 0, decrypted = 0;
        for (int j = 0; j < n; ++j) input[j] = (unsigned char)(j * 7 + i);
        iv[0] = (unsigned char)(i + 1);
        CHECK(PltEncryptMessage(enc, algorithm, flags, key, 16, iv, iv_len, tag, tag_len,
                                input, n, wire + tag_len, &encrypted));
        CHECK(encrypted > 0 && encrypted <= n + 16);
        CHECK(fwrite(wire, 1, encrypted + tag_len, stdout) == (size_t)(encrypted + tag_len));
        // Legacy input encrypts a continuous CBC stream and pads only incomplete blocks.
        if (flags == CIPHER_FLAG_PAD_TO_BLOCK_SIZE) {
            CHECK(encrypted == ROUND_TO_PKCS7_PADDED_LEN(n));
            continue;
        }
        CHECK(PltDecryptMessage(dec, algorithm, flags, key, 16, iv, iv_len, tag, tag_len,
                                wire + tag_len, encrypted, output, &decrypted));
        CHECK(decrypted == n && !memcmp(input, output, n));
        if (tag) {
            tag[0] ^= 1;
            CHECK(!PltDecryptMessage(dec, algorithm, flags, key, 16, iv, iv_len, tag, tag_len,
                                     wire + tag_len, encrypted, output, &decrypted));
        }
    }
    PltDestroyCryptoContext(dec);
    PltDestroyCryptoContext(enc);
}

int main(void) {
    unsigned char a[32] = {0}, b[32] = {0}, zero[32] = {0};
    fprintf(stderr, "%s\n", OpenSSL_version(OPENSSL_VERSION));
    CHECK(RAND_bytes(a, 32) == 1);
    PltGenerateRandomData(b, 32);
    CHECK(memcmp(a, zero, 32) && memcmp(b, zero, 32) && memcmp(a, b, 32));
    known_answer();
    messages(ALGORITHM_AES_GCM, 12, 0);
    messages(ALGORITHM_AES_GCM, 16, 0);
    messages(ALGORITHM_AES_CBC, 16, CIPHER_FLAG_RESET_IV | CIPHER_FLAG_FINISH);
    messages(ALGORITHM_AES_CBC, 16, CIPHER_FLAG_PAD_TO_BLOCK_SIZE);
    return fflush(stdout) != 0;
}
