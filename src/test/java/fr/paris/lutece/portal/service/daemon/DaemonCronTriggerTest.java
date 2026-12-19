/*
 * Copyright (c) 2002-2025, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.portal.service.daemon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;

import jakarta.enterprise.concurrent.CronTrigger;

/**
 * Next run times of the CronTrigger built by DaemonScheduler, at fixed reference times (LUT-36269): the CronTrigger of
 * jakartaee-api 10.0.0 threw ArrayIndexOutOfBoundsException in nextHour when the reference hour was before the first
 * hour of the cron (from 00:00 to 02:59 for "0 0 3 * * ?").
 */
public class DaemonCronTriggerTest
{
    private static final String[] ZONES = { "Europe/Paris", "UTC" };

    @Test
    public void testDailyCronAtEveryHour( )
    {
        for ( String strZone : ZONES )
        {
            ZoneId zone = ZoneId.of( strZone );
            for ( int nHour = 0; nHour < 24; nHour++ )
            {
                ZonedDateTime reference = ZonedDateTime.of( 2026, 12, 19, nHour, 19, 0, 0, zone );
                ZonedDateTime expected = ZonedDateTime.of( 2026, 12, nHour < 3 ? 19 : 20, 3, 0, 0, 0, zone );
                assertEquals( expected, new CronTrigger( "0 0 3 * * ?", zone ).getNextRunTime( null, reference ), strZone + " " + reference );
                assertEquals( expected, new CronTrigger( "0 0 3 * * *", zone ).getNextRunTime( null, reference ), strZone + " " + reference );
            }
        }
    }

    @Test
    public void testReferenceBeforeAndAfterTheCronHour( )
    {
        ZoneId zone = ZoneId.of( "Europe/Paris" );
        // the failure of the night: 00:19, before the cron hour
        assertEquals( ZonedDateTime.of( 2026, 12, 19, 3, 0, 0, 0, zone ),
                new CronTrigger( "0 0 3 * * ?", zone ).getNextRunTime( null, ZonedDateTime.of( 2026, 12, 19, 0, 19, 0, 0, zone ) ) );
        assertEquals( ZonedDateTime.of( 2026, 12, 20, 3, 0, 0, 0, zone ),
                new CronTrigger( "0 0 3 * * ?", zone ).getNextRunTime( null, ZonedDateTime.of( 2026, 12, 19, 4, 19, 0, 0, zone ) ) );
        // several hours: before the first one
        assertEquals( ZonedDateTime.of( 2026, 12, 19, 1, 0, 0, 0, zone ),
                new CronTrigger( "0 0 1,13 * * ?", zone ).getNextRunTime( null, ZonedDateTime.of( 2026, 12, 19, 0, 19, 0, 0, zone ) ) );
        assertEquals( ZonedDateTime.of( 2026, 12, 20, 23, 30, 0, 0, zone ).minusDays( 1 ),
                new CronTrigger( "0 30 23 * * ?", zone ).getNextRunTime( null, ZonedDateTime.of( 2026, 12, 19, 12, 19, 0, 0, zone ) ) );
    }
}
