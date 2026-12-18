/*
 * Copyright (c) 2002-2026, City of Paris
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
package fr.paris.lutece.portal.service.init;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * Tests of the startup state of the services started for the tests
 */
public class AppInitStartupStateTest extends LuteceTestCase
{
    @Test
    public void testStartedState( )
    {
        assertEquals( StartupState.STARTED, AppInit.getStartupState( ) );
        assertTrue( AppInit.isWebappSuccessfullyLoaded( ) );
        assertTrue( AppInit.isInitAttempted( ) );
    }

    @Test
    public void testCheckConnection( ) throws Exception
    {
        // the connection used to wait for the database is given back to the pool
        for ( int i = 0; i < 20; i++ )
        {
            AppConnectionService.checkConnection( );
        }
    }

    @Test
    public void testSecondInitIsIgnored( )
    {
        // the services are initialized once: a second call does not register them again
        long lStart = System.currentTimeMillis( );
        AppInit.initServices( null, "WEB-INF/conf/" );
        assertTrue( System.currentTimeMillis( ) - lStart < 1000 );
        assertEquals( StartupState.STARTED, AppInit.getStartupState( ) );
    }
}
