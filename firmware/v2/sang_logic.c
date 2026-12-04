#include "sang_logic.h"
#include <stdio.h>
uint16_t sang_fan_duty(int16_t t,uint16_t h){if(t>=310&&h>=900)return 1000;if(t>=280&&h>=850)return 650;if(t>=250&&h>=800)return 350;return 0;}
int sang_encode(char *out,size_t size,const SangTelemetry *s){
 if(!out||!size||!s)return -1;
 int n=0;
 if(s->dht_ok){int t=s->temperature;unsigned a=(unsigned)(t<0?-t:t);n=snprintf(out,size,"TEMP=%s%u.%u,HUM=%u.%u,",t<0?"-":"",a/10,a%10,(unsigned)s->humidity/10,(unsigned)s->humidity%10);if(n<0||(size_t)n>=size)return -1;}
 int m=snprintf(out+n,size-(size_t)n,"LIGHT=%u,DOOR=%u,GARAGE=%u,SMOKE=%u,FAN=%u,PASS=%u\n",(unsigned)s->day,(unsigned)s->door,(unsigned)s->garage,(unsigned)s->smoke,(unsigned)s->fan,(unsigned)s->pass);
 return m<0||(size_t)m>=size-(size_t)n?-1:n+m;
}
