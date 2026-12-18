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
package fr.paris.lutece.portal.service.datastore;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.init.StartupState;
import fr.paris.lutece.portal.service.init.StartupStateTestUtils;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * After a failed startup, the datastore does not use the database: the beans created at the end of the deployment (eager caches reading their
 * status) must not fail the deployment when the database is not reachable
 */
public class DatastoreServiceStartupFailedTest extends LuteceTestCase
{
    private static final String PREFIX = "core.test.startupFailed.";
    private static final String KEY = PREFIX + "key";
    private static final String KEY_WRITTEN = PREFIX + "written";

    @Test
    public void testDatabaseNotUsedAfterFailedStartup( ) throws Exception
    {
        DatastoreService.setDataValue( KEY, "stored" );
        try
        {
            StartupStateTestUtils.callInState( StartupState.FAILED, ( ) -> {
                // reads: the default values, not the stored ones
                assertEquals( "default", DatastoreService.getDataValue( KEY, "default" ) );
                assertEquals( "default", DatastoreService.getInstanceDataValue( KEY, "default" ) );
                assertFalse( DatastoreService.existsKey( KEY ) );
                assertTrue( DatastoreService.getDataByPrefix( PREFIX ).isEmpty( ) );
                // writes: ignored
                DatastoreService.setDataValue( KEY_WRITTEN, "value" );
                assertFalse( DatastoreService.insertDataValueIfAbsent( KEY_WRITTEN, "value" ) );
                DatastoreService.removeData( KEY );
                return null;
            } );
            // the datastore is not disabled for good: once started, the database is used again
            assertEquals( "stored", DatastoreService.getDataValue( KEY, "default" ) );
            assertFalse( DatastoreService.existsKey( KEY_WRITTEN ) );
        }
        finally
        {
            DatastoreService.removeData( KEY );
            DatastoreService.removeData( KEY_WRITTEN );
        }
    }

    @Test
    public void testDatabaseUsedWhileStarting( ) throws Exception
    {
        // during the startup, the database is reachable once the pool is created: the datastore uses it
        DatastoreService.setDataValue( KEY, "stored" );
        try
        {
            assertEquals( "stored",
                    StartupStateTestUtils.callInState( StartupState.STARTING, ( ) -> DatastoreService.getDataValue( KEY, "default" ) ) );
        }
        finally
        {
            DatastoreService.removeData( KEY );
        }
    }
}
