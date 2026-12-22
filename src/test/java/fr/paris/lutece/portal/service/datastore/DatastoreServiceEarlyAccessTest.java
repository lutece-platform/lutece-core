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

import java.lang.reflect.Field;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.init.StartupState;
import fr.paris.lutece.portal.service.init.StartupStateTestUtils;
import fr.paris.lutece.portal.service.util.NoDatabaseException;
import fr.paris.lutece.portal.web.l10n.LocaleService;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * LUT-36272: the services start in the background, so a bean created by the container during the deployment (the message interpolator of the
 * bean validation built by JAX-RS) may read the datastore before the database pool exists. The default value is given, the datastore is not
 * disabled, and the real value is read once the services are started.
 */
public class DatastoreServiceEarlyAccessTest extends LuteceTestCase
{
    private static final String KEY = "portal.test36272.earlyAccess";
    private static final String KEY_LANGUAGE = "portal.site.site_property.locale.default";

    @Test
    public void testReadBeforeThePoolDoesNotDisableTheDatastore( ) throws Exception
    {
        String strSavedLanguage = DatastoreService.getInstanceDataValue( KEY_LANGUAGE, null );
        DatastoreService.setDataValue( KEY, "real" );
        DatastoreService.setInstanceDataValue( KEY_LANGUAGE, "fr" );
        try
        {
            // during the deployment: STARTING, no pool yet
            String strEarly = StartupStateTestUtils.callInState( StartupState.STARTING, ( ) -> withoutPool( ( ) -> {
                // the path seen on the bench: LuteceMessageInterpolator -> LocaleService.getDefault -> DatastoreService.getInstanceDataValue
                LocaleService.getDefault( );
                return DatastoreService.getDataValue( KEY, "default" );
            } ) );
            assertEquals( "default", strEarly );
            assertTrue( DatastoreService.isEnabled( ), "the datastore must not be disabled for good during the startup" );

            // once the services are started, the real values are read
            assertEquals( "real", DatastoreService.getDataValue( KEY, "default" ) );
            assertEquals( Locale.FRENCH.getLanguage( ), LocaleService.getDefault( ).getLanguage( ) );
        }
        finally
        {
            DatastoreService.removeData( KEY );
            if ( strSavedLanguage == null )
            {
                DatastoreService.removeInstanceData( KEY_LANGUAGE );
            }
            else
            {
                DatastoreService.setInstanceDataValue( KEY_LANGUAGE, strSavedLanguage );
            }
            LocaleService.getDefault( );
        }
    }

    @Test
    public void testNoDatabaseExceptionDisablesOnlyAfterTheStartup( )
    {
        assertFalse( DatastoreService.isToDisable( StartupState.STARTING ) );
        assertTrue( DatastoreService.isToDisable( StartupState.STARTED ) );
        assertTrue( DatastoreService.isToDisable( StartupState.FAILED ) );
        // the exception still exists for the code that needs it
        assertNotNull( new NoDatabaseException( "no pool" ) );
    }

    /** runs a step without the default pool of the application, as during the deployment */
    private static <T> T withoutPool( java.util.concurrent.Callable<T> step ) throws Exception
    {
        Field field = AppConnectionService.class.getDeclaredField( "_connectionService" );
        field.setAccessible( true );
        Object saved = field.get( null );
        field.set( null, null );
        try
        {
            return step.call( );
        }
        finally
        {
            field.set( null, saved );
        }
    }
}
