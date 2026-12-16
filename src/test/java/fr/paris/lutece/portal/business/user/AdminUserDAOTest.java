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

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminAuthentication;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.password.IPassword;
import fr.paris.lutece.util.password.IPasswordFactory;
import jakarta.inject.Inject;

public class AdminUserDAOTest extends LuteceTestCase
{
    @Inject
    private IAdminUserDAO adminUserDAO;
    @Inject
    private IPasswordFactory passwordFactory;

    @Test
    public void testInsertLuteceDefaultAdminUser( )
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );

        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( randomUsername ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );

        try
        {
            LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
            assertEquals( randomUsername, storedUser.getAccessCode( ) );
            assertEquals( randomUsername, storedUser.getFirstName( ) );
            assertEquals( randomUsername, storedUser.getLastName( ) );
            assertEquals( randomUsername + "@lutece.fr", storedUser.getEmail( ) );
            assertTrue( storedUser.getPassword( ).check( randomUsername ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testLoadDefaultAdminUser( )
    {
        LuteceDefaultAdminUser user = AdminUserTestUtils.createUser( passwordFactory, 2 );
        try
        {
            user.setLocale( Locale.FRENCH );
            user.setWorkgroupKey( "all" );
            AdminUserHome.update( user, PasswordUpdateMode.IGNORE );
            AdminUserHome.updateUserExpirationDate( user.getUserId( ), null );

            LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
            assertEquals( user.getAccessCode( ), storedUser.getAccessCode( ) );
            assertEquals( user.getFirstName( ), storedUser.getFirstName( ) );
            assertEquals( user.getLastName( ), storedUser.getLastName( ) );
            assertEquals( user.getEmail( ), storedUser.getEmail( ) );
            assertEquals( AdminUser.ACTIVE_CODE, storedUser.getStatus( ) );
            assertTrue( storedUser.getPassword( ).check( AdminUserTestUtils.PASSWORD ) );
            assertEquals( Locale.FRENCH, storedUser.getLocale( ) );
            assertEquals( 2, storedUser.getUserLevel( ) );
            assertFalse( storedUser.getAccessibilityMode( ) );
            assertNull( storedUser.getAccountMaxValidDate( ) );
            assertEquals( "all", storedUser.getWorkgroupKey( ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testStoreLuteceDefaultAdminUser( )
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );

        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( randomUsername ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );

        try
        {
            LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
            String changedRandomUsername = randomUsername + "_2";
            storedUser.setAccessCode( changedRandomUsername );
            storedUser.setFirstName( changedRandomUsername );
            storedUser.setLastName( changedRandomUsername );
            storedUser.setEmail( changedRandomUsername + "@lutece.fr" );
            storedUser.setPassword( passwordFactory.getPasswordFromCleartext( changedRandomUsername ) );

            adminUserDAO.store( storedUser, PasswordUpdateMode.UPDATE );

            storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );

            assertEquals( changedRandomUsername, storedUser.getAccessCode( ) );
            assertEquals( changedRandomUsername, storedUser.getFirstName( ) );
            assertEquals( changedRandomUsername, storedUser.getLastName( ) );
            assertEquals( changedRandomUsername + "@lutece.fr", storedUser.getEmail( ) );
            assertTrue( storedUser.getPassword( ).check( changedRandomUsername ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testStoreLuteceDefaultAdminUserIgnorePassword( )
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );

        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( randomUsername ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );

        try
        {
            LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
            String changedRandomUsername = randomUsername + "_2";
            storedUser.setAccessCode( changedRandomUsername );
            storedUser.setFirstName( changedRandomUsername );
            storedUser.setLastName( changedRandomUsername );
            storedUser.setEmail( changedRandomUsername + "@lutece.fr" );
            storedUser.setPassword( passwordFactory.getPasswordFromCleartext( changedRandomUsername ) );

            adminUserDAO.store( storedUser, PasswordUpdateMode.IGNORE );

            storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );

            assertEquals( changedRandomUsername, storedUser.getAccessCode( ) );
            assertEquals( changedRandomUsername, storedUser.getFirstName( ) );
            assertEquals( changedRandomUsername, storedUser.getLastName( ) );
            assertEquals( changedRandomUsername + "@lutece.fr", storedUser.getEmail( ) );
            assertTrue( storedUser.getPassword( ).check( randomUsername ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testPasswordHistory( )
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );

        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( randomUsername ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );

        try
        {
            adminUserDAO.insertNewPasswordInHistory( passwordFactory.getPasswordFromCleartext( "1" ), user.getUserId( ) );
            Thread.sleep( 1000 ); // Need this because the PRIMARY KEY uses the timestamp
            adminUserDAO.insertNewPasswordInHistory( passwordFactory.getPasswordFromCleartext( "2" ), user.getUserId( ) );
            Thread.sleep( 1000 ); // Need this because the PRIMARY KEY uses the timestamp
            adminUserDAO.insertNewPasswordInHistory( passwordFactory.getPasswordFromCleartext( "3" ), user.getUserId( ) );

            List<IPassword> passwords = adminUserDAO.selectUserPasswordHistory( user.getUserId( ) );
            assertNotNull( passwords );
            assertEquals( 3, passwords.size( ) );
            assertTrue( passwords.get( 0 ).check( "3" ) );
            assertTrue( passwords.get( 1 ).check( "2" ) );
            assertTrue( passwords.get( 2 ).check( "1" ) );
        }
        catch( InterruptedException e )
        {
            throw new RuntimeException( e ); // Should not happen
        }
        finally
        {
            try
            {
                adminUserDAO.removeAllPasswordHistoryForUser( user.getUserId( ) );
            }
            finally
            {
            }
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * Storing an expired account (password set by an administrator, reset by e-mail) keeps its status 5: it is not turned into « anonymized »
     */
    @Test
    public void testStoreExpiredUserKeepsItsStatus( )
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );

        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( randomUsername ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        user.setStatus( AdminUser.EXPIRED_CODE );
        adminUserDAO.insert( user );

        try
        {
            assertEquals( AdminUser.EXPIRED_CODE, adminUserDAO.loadDefaultAdminUser( user.getUserId( ) ).getRealStatus( ) );

            LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
            storedUser.setPassword( passwordFactory.getPasswordFromCleartext( randomUsername + "2" ) );
            adminUserDAO.store( storedUser, PasswordUpdateMode.UPDATE );

            assertEquals( AdminUser.EXPIRED_CODE, adminUserDAO.loadDefaultAdminUser( user.getUserId( ) ).getRealStatus( ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * The users of a role are loaded with their level (the assignment screen compares it with the level of the connected user)
     */
    @Test
    public void testSelectUsersByRoleLoadsTheLevel( )
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( randomUsername ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        user.setUserLevel( 3 );
        adminUserDAO.insert( user );
        adminUserDAO.insertRolesListForUser( user.getUserId( ), "all_site_manager" );
        try
        {
            AdminUser loaded = adminUserDAO.selectUsersByRole( "all_site_manager" ).stream( ).filter( u -> u.getUserId( ) == user.getUserId( ) ).findFirst( )
                    .orElseThrow( );
            assertEquals( 3, loaded.getUserLevel( ) );
        }
        finally
        {
            adminUserDAO.deleteAllRolesForUser( user.getUserId( ) );
            AdminUserTestUtils.removeUser( user );
        }
    }
}
