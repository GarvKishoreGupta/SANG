#include "../sang_logic.h"
#include <assert.h>
#include <string.h>
int main(void){
 assert(sang_fan_duty(249,1000)==0);assert(sang_fan_duty(250,799)==0);assert(sang_fan_duty(250,800)==350);assert(sang_fan_duty(280,850)==650);assert(sang_fan_duty(310,900)==1000);
 SangTelemetry s={-5,865,1,1,0,1,0,1,2};char b[160];assert(sang_encode(b,sizeof b,&s)>0);assert(strcmp(b,"TEMP=-0.5,HUM=86.5,LIGHT=1,DOOR=0,GARAGE=1,SMOKE=0,FAN=1,PASS=2\n")==0);assert(sang_encode(b,4,&s)==-1);s.dht_ok=0;assert(sang_encode(b,sizeof b,&s)>0);assert(strstr(b,"TEMP")==0);return 0;
}
