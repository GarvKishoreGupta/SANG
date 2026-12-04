#ifndef SANG_LOGIC_H
#define SANG_LOGIC_H
#include <stdint.h>
#include <stddef.h>
typedef struct { int16_t temperature; uint16_t humidity; uint8_t dht_ok, day, door, garage, smoke, fan, pass; } SangTelemetry;
uint16_t sang_fan_duty(int16_t t, uint16_t h);
int sang_encode(char *out, size_t size, const SangTelemetry *s);
#endif
