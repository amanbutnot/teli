#import <Foundation/Foundation.h>
#include "native_darwin.h"

int dp_read_thermal_state(void) {
    @autoreleasepool {
        NSProcessInfoThermalState st = [[NSProcessInfo processInfo] thermalState];
        switch (st) {
            case NSProcessInfoThermalStateNominal:  return 0;
            case NSProcessInfoThermalStateFair:     return 1;
            case NSProcessInfoThermalStateSerious:  return 2;
            case NSProcessInfoThermalStateCritical: return 3;
            default: return -1;
        }
    }
}
