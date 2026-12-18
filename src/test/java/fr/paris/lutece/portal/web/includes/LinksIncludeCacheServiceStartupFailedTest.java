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
package fr.paris.lutece.portal.web.includes;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.cache.CacheConfigUtil;
import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.init.StartupState;
import fr.paris.lutece.portal.service.init.StartupStateTestUtils;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * Scenario of a database down for good (LUT-36243): after the failed startup, the container still creates the beans that observe
 * {@code @Initialized(ApplicationScoped.class)} to be created eagerly, such as LinksIncludeCacheService whose @PostConstruct creates its cache and
 * reads its status. The creation must not read the database, otherwise it fails the deployment and the 503 of StartupStateFilter is never served.
 */
public class LinksIncludeCacheServiceStartupFailedTest extends LuteceTestCase
{
    private static final String KEY_STATUS = CacheConfigUtil.getDSKey( LinksIncludeCacheService.SERVICE_NAME, ".enabled" );

    @Test
    public void testCreationAfterFailedStartup( ) throws Exception
    {
        String strSaved = DatastoreService.getInstanceDataValue( KEY_STATUS, null );
        // a status saved in the database: disabled
        DatastoreService.setInstanceDataValue( KEY_STATUS, "0" );
        try
        {
            LinksIncludeCacheService service = StartupStateTestUtils.callInState( StartupState.FAILED, ( ) -> {
                LinksIncludeCacheService created = new LinksIncludeCacheService( );
                created.init( );
                return created;
            } );
            // the database was not read: the cache has the status given by the service (enabled), not the saved one
            assertTrue( service.isCacheEnable( ) );
        }
        finally
        {
            if ( strSaved == null )
            {
                DatastoreService.removeInstanceData( KEY_STATUS );
            }
            else
            {
                DatastoreService.setInstanceDataValue( KEY_STATUS, strSaved );
            }
        }
    }
}
