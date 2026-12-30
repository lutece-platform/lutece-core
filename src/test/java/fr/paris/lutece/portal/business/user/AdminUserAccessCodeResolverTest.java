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
package fr.paris.lutece.portal.business.user;

import java.util.List;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.authentication.ILuteceDefaultAdminUserDAO;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminAuthentication;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.password.IPasswordFactory;
import fr.paris.lutece.util.sql.DAOUtil;
import jakarta.inject.Inject;

/**
 * The administrator of an access code: on PostgreSQL the access codes are compared without case (collation lutece_ci), emulated here on HSQLDB
 * with the type VARCHAR_IGNORECASE. Where several users match an access code, the user whose access code is exactly the one given is chosen,
 * otherwise none.
 */
public class AdminUserAccessCodeResolverTest extends LuteceTestCase
{
    private static final String OTHER_PASSWORD = "Junit_Other_Password_2";
    private static final String SQL_UPDATE_ACCESS_CODE = "UPDATE core_admin_user SET access_code = ? WHERE id_user = ? ";

    @Inject
    private IPasswordFactory _passwordFactory;
    @Inject
    private ILuteceDefaultAdminUserDAO _defaultAdminUserDAO;

    private static void setAccessCode( AdminUser user, String strAccessCode )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_UPDATE_ACCESS_CODE ) )
        {
            daoUtil.setString( 1, strAccessCode );
            daoUtil.setInt( 2, user.getUserId( ) );
            daoUtil.executeUpdate( );
        }
        user.setAccessCode( strAccessCode );
    }

    /**
     * The choice among the users that match an access code
     */
    @Test
    public void testResolve( )
    {
        assertEquals( 2, AdminUserAccessCodeResolver.resolve( "Admin", List.of( 1, 2, 3 ), List.of( "admin", "Admin", "ADMIN" ) ) );
        assertEquals( 1, AdminUserAccessCodeResolver.resolve( "admin", List.of( 1 ), List.of( "Admin" ) ) );
        assertEquals( -1, AdminUserAccessCodeResolver.resolve( "aDMIN", List.of( 1, 2 ), List.of( "admin", "Admin" ) ) );
        assertEquals( -1, AdminUserAccessCodeResolver.resolve( "admin", List.of( 1, 2 ), List.of( "admin", "admin" ) ) );
        assertEquals( -1, AdminUserAccessCodeResolver.resolve( "admin", List.of( ), List.of( ) ) );
        assertEquals( -1, AdminUserAccessCodeResolver.findUserId( null ) );
    }

    /**
     * With access codes compared without case: a single user is found whatever the case; two users differing only by case are each found with their
     * exact access code, and a third case designates none of them, for the lookup, the password and its update
     */
    @Test
    public void testLookupsWithAccessCodesComparedWithoutCase( )
    {
        LuteceDefaultAdminUser first = null;
        LuteceDefaultAdminUser second = null;
        // a site where the unique constraint is not added yet: two access codes differ only by case
        AccessCodeCaseEmulation.compareWithoutCase( false );

        try
        {
            String strAccessCode = "Junit_Case_" + System.nanoTime( );
            first = AdminUserTestUtils.createUser( _passwordFactory, 0 );
            setAccessCode( first, strAccessCode );

            assertEquals( first.getUserId( ), AdminUserHome.findUserByLogin( strAccessCode.toLowerCase( ) ).getUserId( ) );
            assertEquals( strAccessCode, AdminUserHome.findUserByLogin( strAccessCode.toUpperCase( ) ).getAccessCode( ) );
            assertTrue( _defaultAdminUserDAO.loadPassword( strAccessCode.toUpperCase( ) ).check( AdminUserTestUtils.PASSWORD ) );
            LuteceDefaultAdminUser loaded = _defaultAdminUserDAO.load( strAccessCode.toUpperCase( ), new LuteceDefaultAdminAuthentication( ) );
            assertEquals( strAccessCode, loaded.getAccessCode( ), "the stored access code, not the typed one" );

            second = AdminUserTestUtils.createUser( _passwordFactory, 0 );
            String strUpper = strAccessCode.toUpperCase( );
            setAccessCode( second, strUpper );
            _defaultAdminUserDAO.store( strUpper, _passwordFactory.getPasswordFromCleartext( OTHER_PASSWORD ) );

            assertEquals( first.getUserId( ), AdminUserHome.findUserByLogin( strAccessCode ).getUserId( ) );
            assertEquals( second.getUserId( ), AdminUserHome.findUserByLogin( strUpper ).getUserId( ) );
            assertEquals( second.getUserId( ), AdminUserHome.findUserByLogin( strUpper, new AdminUser( ) ).getUserId( ) );
            assertTrue( _defaultAdminUserDAO.loadPassword( strAccessCode ).check( AdminUserTestUtils.PASSWORD ), "only the exact user got the new password" );
            assertTrue( _defaultAdminUserDAO.loadPassword( strUpper ).check( OTHER_PASSWORD ) );

            String strNoExactMatch = strAccessCode.toLowerCase( );
            try ( LogCapture log = new LogCapture( AdminUserAccessCodeResolver.class.getName( ) ) )
            {
                assertNull( AdminUserHome.findUserByLogin( strNoExactMatch ) );
                List<String> listWarnings = log.messages( Level.WARN );
                assertEquals( 1, listWarnings.size( ), listWarnings.toString( ) );
                assertTrue( listWarnings.get( 0 ).startsWith( "2 administrators" ), listWarnings.get( 0 ) );
                assertFalse( listWarnings.get( 0 ).toLowerCase( ).contains( strNoExactMatch ), "the access code is not logged" );
            }
            assertNull( AdminUserHome.findUserByLogin( strNoExactMatch, new AdminUser( ) ) );
            assertFalse( _defaultAdminUserDAO.loadPassword( strNoExactMatch ).check( AdminUserTestUtils.PASSWORD ) );
            assertFalse( _defaultAdminUserDAO.loadPassword( strNoExactMatch ).check( OTHER_PASSWORD ) );
            assertThrows( AppException.class, ( ) -> _defaultAdminUserDAO.load( strNoExactMatch, new LuteceDefaultAdminAuthentication( ) ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( first );
            AdminUserTestUtils.removeUser( second );
            AccessCodeCaseEmulation.restore( false );
        }
    }
}
