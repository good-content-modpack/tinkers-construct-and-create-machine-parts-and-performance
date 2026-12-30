package com.goodcontent.machineparts.integration.compressed;

import com.goodcontent.machineparts.integration.pneupressure.FluxWork;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopPowerTest {
    @Test void reversalAndDisplacementPreservePaidWork() {
        int setting = 256;
        for (int rpm : new int[]{256,128,64,32,16,8}) {
            assertEquals(rpm, setting);
            assertEquals(-rpm, AirDrive.next(setting, true));
            for (double rating : new double[]{.75, 1, 1.5}) {
                double su = 4 * AirDrive.displacement(setting) * AirDrive.speed(setting, rating);
                assertTrue(su <= 1024);
                assertEquals(su / 1024 * 40, AirDrive.flow(-setting, rating, 40, true, true), .0001);
                assertEquals(0, AirDrive.flow(setting, rating, 40, false, true));
                assertEquals(su / 1024 * 4, AirDrive.flow(setting, rating, 40, true, false), .0001);
            }
            setting = AirDrive.next(setting, false);
        }
        assertEquals(256, setting);
        assertEquals(256, AirDrive.valid(Integer.MIN_VALUE));
        assertEquals(256, AirDrive.valid(0));
    }

    @Test void evenIdealGeneratorAndColdCompressorLoseToShaft() {
        double fePerSu = 15 * Math.pow(Math.PI / 30, 2) * 10;
        assertTrue(fePerSu * (30 * Math.PI / 15) * .87 / 10 < 1);
        for (int draw : new int[]{30,40,60,100,244,245,500,10000}) {
            int paid = FluxWork.charge(draw);
            assertTrue(paid > 0 && paid <= 100000);
            for (float cooling : new float[]{0, .25f, .75f, 1}) {
                float air = FluxWork.output(draw * cooling / 5, draw);
                assertTrue(paid / fePerSu > air * 2048 / 20);
                assertTrue(air * 1024 / 40 < paid / fePerSu);
                assertTrue(air * .25 < paid);
            }
        }
    }
}
