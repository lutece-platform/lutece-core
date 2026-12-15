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
import java.sql.Timestamp;

import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.right.RightHome;
import fr.paris.lutece.portal.business.user.attribute.AdminUserFieldHome;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.util.password.IPasswordFactory;
import fr.paris.lutece.util.sql.DAOUtil;

/**
 * Creates the back office users a test needs and removes them afterwards, with everything attached to them.
 * <p>
 * The tests share one database: a test that signs in, modifies or locks a user of the initial data (the "admin" account) changes what the
 * next tests find, in an order that depends on the run. A test creates its own users in its set up and removes them in its tear down.
 * </p>
 */
public final class AdminUserTestUtils
{
    /** The password of the users created here */
    public static final String PASSWORD = "Junit_Password_1";

    private static final String SQL_DELETE_CONNECTION_LOGS = "DELETE FROM core_connections_log WHERE access_code = ? ";
    private static final String SQL_DELETE_CONNECTION_LOGS_FROM_ADDRESS = "DELETE FROM core_connections_log WHERE ip_address = ? ";
    private static final String SQL_DELETE_WORKGROUPS = "DELETE FROM core_admin_workgroup_user WHERE id_user = ? ";
    private static final String[] ADMINISTRATOR_ROLES = { "all_site_manager", "super_admin" };
    private static final long ONE_YEAR_MS = 365L * 24 * 3600 * 1000;
    private static final SecureRandom RANDOM = new SecureRandom( );

    private AdminUserTestUtils( )
    {
    }

    /**
     * Creates an active user with a random access code and the password {@link #PASSWORD}, valid for a year.
     *
     * @param passwordFactory
     *            the password factory
     * @param nLevel
     *            the level of the user
     * @param rights
     *            the rights given to the user
     * @return the user as stored, with its rights and roles loaded as at login
     */
    public static LuteceDefaultAdminUser createUser( IPasswordFactory passwordFactory, int nLevel, String... rights )
    {
        String strName = "junit_" + Long.toHexString( RANDOM.nextLong( ) );
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( );
        user.setAccessCode( strName );
        user.setFirstName( strName );
        user.setLastName( strName );
        user.setEmail( strName + "@lutece.fr" );
        user.setUserLevel( nLevel );
        user.setStatus( AdminUser.ACTIVE_CODE );
        user.setPasswordReset( false );
        user.setPassword( passwordFactory.getPasswordFromCleartext( PASSWORD ) );
        Timestamp inAYear = new Timestamp( System.currentTimeMillis( ) + ONE_YEAR_MS );
        user.setPasswordMaxValidDate( inAYear );
        user.setAccountMaxValidDate( inAYear );
        AdminUserHome.create( user );
        for ( String strRight : rights )
        {
            AdminUserHome.createRightForUser( user.getUserId( ), strRight );
        }
        return reload( user );
    }

    /**
     * Creates an administrator of level 0 with every right and the administrator roles, like the "admin" account of the initial data.
     *
     * @param passwordFactory
     *            the password factory
     * @return the user as stored, with its rights and roles loaded as at login
     */
    public static LuteceDefaultAdminUser createAdministrator( IPasswordFactory passwordFactory )
    {
        LuteceDefaultAdminUser user = createUser( passwordFactory, 0, RightHome.getRightsList( ).stream( ).map( Right::getId ).toArray( String[]::new ) );
        for ( String strRole : ADMINISTRATOR_ROLES )
        {
            AdminUserHome.createRoleForUser( user.getUserId( ), strRole );
        }
        return reload( user );
    }

    /**
     * Reloads a user from the database with its rights and roles, as at login.
     *
     * @param user
     *            the user
     * @return the user as stored
     */
    public static LuteceDefaultAdminUser reload( AdminUser user )
    {
        LuteceDefaultAdminUser stored = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) );
        stored.setRights( AdminUserHome.getRightsListForUser( user.getUserId( ) ) );
        stored.setRoles( AdminUserHome.getRolesListForUser( user.getUserId( ) ) );
        return stored;
    }

    /**
     * Removes a user created by a test with its rights, roles, workgroups, attributes, password history and connection logs. Does nothing
     * for a null user, so that a tear down may call it whatever the set up created.
     *
     * @param user
     *            the user, may be null
     */
    public static void removeUser( AdminUser user )
    {
        if ( user == null )
        {
            return;
        }
        int nUserId = user.getUserId( );
        AdminUserHome.removeAllRightsForUser( nUserId );
        AdminUserHome.removeAllRolesForUser( nUserId );
        AdminUserHome.removeAllPasswordHistoryForUser( nUserId );
        AdminUserFieldHome.removeUserFieldsFromIdUser( nUserId );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_DELETE_WORKGROUPS ) )
        {
            daoUtil.setInt( 1, nUserId );
            daoUtil.executeUpdate( );
        }
        removeConnectionLogs( user.getAccessCode( ) );
        AdminUserHome.remove( nUserId );
    }

    /**
     * Removes the connection logs (login failures and attempts) of an access code: they lock the access code for the next tests.
     *
     * @param strAccessCode
     *            the access code
     */
    public static void removeConnectionLogs( String strAccessCode )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_DELETE_CONNECTION_LOGS ) )
        {
            daoUtil.setString( 1, strAccessCode );
            daoUtil.executeUpdate( );
        }
    }

    /**
     * Removes the connection logs of an address, whatever the access codes tried from it.
     *
     * @param strIpAddress
     *            the address
     */
    public static void removeConnectionLogsFromAddress( String strIpAddress )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_DELETE_CONNECTION_LOGS_FROM_ADDRESS ) )
        {
            daoUtil.setString( 1, strIpAddress );
            daoUtil.executeUpdate( );
        }
    }
}
