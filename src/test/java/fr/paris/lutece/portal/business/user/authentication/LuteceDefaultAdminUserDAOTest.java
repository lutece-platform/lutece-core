/*
 * Copyright (c) 2002-2022, City of Paris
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
package fr.paris.lutece.portal.business.user.authentication;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.password.IPassword;
import fr.paris.lutece.util.password.IPasswordFactory;
import jakarta.inject.Inject;

public class LuteceDefaultAdminUserDAOTest extends LuteceTestCase
{
    @Inject
    private ILuteceDefaultAdminUserDAO dao;
    @Inject
    private IPasswordFactory passwordFactory;

    @Test
    public void testLoadPassword( )
    {
        LuteceDefaultAdminUser user = AdminUserTestUtils.createUser( passwordFactory, 0 );
        try
        {
            IPassword password = dao.loadPassword( user.getAccessCode( ) );
            assertNotNull( password );
            assertTrue( password.check( AdminUserTestUtils.PASSWORD ) );

            password = dao.loadPassword( user.getAccessCode( ) + "DOES_NOT_EXIST" );
            assertNotNull( password );
            assertFalse( password.check( AdminUserTestUtils.PASSWORD ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * One connection is enough for each request: requests that hold a connection and wait for a second one would wait for each other when the pool is empty
     */
    @Test
    public void testOneConnectionIsEnough( ) throws Exception
    {
        Properties properties = new Properties( );
        try ( InputStream input = Files.newInputStream( Path.of( AppPathService.getWebAppPath( ), "WEB-INF", "conf", "db.properties" ) ) )
        {
            properties.load( input );
        }
        int nTaken = Integer.parseInt( properties.getProperty( "portal.maxconns" ).trim( ) ) - 1;
        LuteceDefaultAdminUser user = AdminUserTestUtils.createUser( passwordFactory, 0 );
        List<Connection> listConnections = new CopyOnWriteArrayList<>( );
        ExecutorService executor = Executors.newSingleThreadExecutor( );
        try
        {
            Future<?> requests = executor.submit( ( ) -> {
                for ( int i = 0; i < nTaken; i++ )
                {
                    listConnections.add( AppConnectionService.getConnection( ) );
                }
                assertTrue( dao.loadPassword( user.getAccessCode( ) ).check( AdminUserTestUtils.PASSWORD ) );
                assertEquals( user.getUserId( ), dao.load( user.getAccessCode( ), new LuteceDefaultAdminAuthentication( ) ).getUserId( ) );
                dao.store( user.getAccessCode( ), passwordFactory.getPasswordFromCleartext( AdminUserTestUtils.PASSWORD ) );
            } );
            requests.get( 20, TimeUnit.SECONDS );
        }
        finally
        {
            // also ends the requests that still wait
            listConnections.forEach( AppConnectionService::freeConnection );
            executor.shutdown( );
            executor.awaitTermination( 20, TimeUnit.SECONDS );
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testStore( )
    {
        IPassword password = passwordFactory.getPassword( "PLAINTEXT:PASSWORD" );
        try
        {
            dao.store( "DOES_NOT_EXIST", password );
            fail( );
        }
        catch( IllegalArgumentException e )
        {
        }
        password = passwordFactory.getPassword( "MD5:319f4d26e3c536b5dd871bb2c52e3178" );
        try
        {
            dao.store( "DOES_NOT_EXIST", password );
            fail( );
        }
        catch( IllegalArgumentException e )
        {
        }
        password = passwordFactory.getPassword( "SHA-1:112bb791304791ddcf692e29fd5cf149b35fea37" );
        try
        {
            dao.store( "DOES_NOT_EXIST", password );
            fail( );
        }
        catch( IllegalArgumentException e )
        {
        }
        password = passwordFactory.getPassword( "SHA-256:0be64ae89ddd24e225434de95d501711339baeee18f009ba9b4369af27d30d60" );
        try
        {
            dao.store( "DOES_NOT_EXIST", password );
            fail( );
        }
        catch( IllegalArgumentException e )
        {
        }
        password = passwordFactory.getDummyPassword( );
        try
        {
            dao.store( "DOES_NOT_EXIST", password );
            fail( );
        }
        catch( UnsupportedOperationException e )
        {
        }
        password = passwordFactory.getPasswordFromCleartext( "PASSWORD" );
        dao.store( "DOES_NOT_EXIST", password );
    }
}
