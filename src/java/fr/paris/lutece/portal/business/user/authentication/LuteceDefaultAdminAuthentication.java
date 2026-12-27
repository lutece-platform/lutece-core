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

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.log.UserLog;
import fr.paris.lutece.portal.business.user.log.UserLogHome;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.util.http.SecurityUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.password.IPassword;
import fr.paris.lutece.util.password.IPasswordFactory;

import java.util.Collection;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import javax.security.auth.login.AccountLockedException;
import javax.security.auth.login.FailedLoginException;
import javax.security.auth.login.LoginException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Default authentication module for admin authentication
 */
@ApplicationScoped
@Named ("adminAuthenticationModule")
public class LuteceDefaultAdminAuthentication implements AdminAuthentication
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // failures of an access code from several addresses reported in the log, as a multiple of the threshold of a pair
    private static final int GLOBAL_WARNING_FACTOR = 10;
    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom( );

    private static final String CONSTANT_LOST_PASSWORD_URL = "jsp/admin/AdminForgotPassword.jsp";
    private static final String CONSTANT_LOST_LOGIN_URL = "jsp/admin/AdminForgotLogin.jsp";
    @Inject
    private ILuteceDefaultAdminUserDAO _dao;

    @Inject
    private IPasswordFactory _passwordFactory;

    /**
     * Setter used by Spring IoC
     * 
     * @param dao
     *            The DAO (defined in the Spring context)
     */
    public void setDao( ILuteceDefaultAdminUserDAO dao )
    {
        _dao = dao;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getAuthServiceName( )
    {
        return "LUTECE DEFAULT AUTHENTICATION";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getAuthType( HttpServletRequest request )
    {
        return HttpServletRequest.BASIC_AUTH;
    }

    /**
     * Logs the attempt as a failure before the check of the password, then counts the failures: concurrent attempts each see the others,
     * so that a burst of simultaneous attempts cannot try more passwords than the threshold, on one instance or several.
     * <ul>
     * <li>The failures of an access code from an address lock this pair only: an anonymous visitor cannot lock the account of an
     * administrator signing in from another address, and the other administrators signing in from the same address (proxy, NAT) are not
     * refused.</li>
     * <li>A separate threshold of failures from one address, whatever the access codes, off by default, locks the address.</li>
     * <li>Many failures of an access code from several addresses are reported in the log.</li>
     * </ul>
     * The locks last until the failures are older than the interval; the refusals of the lock are not logged as failures (they do not
     * extend it).
     *
     * @return the attempt logged, removed again by the caller if the password is right
     * @throws AccountLockedException
     *             if the pair or the address is locked
     */
    private static UserLog reserveAttempt( String strAccessCode, HttpServletRequest request, int nMaxFailed, int nMaxFailedIp, int nIntervalMinutes )
            throws AccountLockedException
    {
        UserLog attempt = new UserLog( );
        attempt.setAccessCode( strAccessCode );
        attempt.setIpAddress( SecurityUtil.getRealIp( request ) );
        // whole seconds: the date is the key of the line removed afterwards, whatever the precision of the column
        attempt.setDateLogin( new java.sql.Timestamp( ( System.currentTimeMillis( ) / 1000L ) * 1000L ) );
        attempt.setLoginStatus( UserLog.LOGIN_IN_PROGRESS_MAX - RANDOM.nextInt( Integer.MAX_VALUE - 1 ) );
        UserLogHome.addUserLog( attempt );
        request.setAttribute( UserLog.ATTRIBUTE_FAILURE_LOGGED, Boolean.TRUE );

        // the counts include this attempt
        if ( ( ( nMaxFailed > 0 ) && ( UserLogHome.getLoginErrorsByAccessCodeAndIp( attempt, nIntervalMinutes ) > nMaxFailed ) )
                || ( ( nMaxFailedIp > 0 ) && ( UserLogHome.getLoginErrors( attempt, nIntervalMinutes ) > nMaxFailedIp ) ) )
        {
            UserLogHome.removeUserLog( attempt );
            request.removeAttribute( UserLog.ATTRIBUTE_FAILURE_LOGGED );
            throw new AccountLockedException( );
        }

        if ( ( nMaxFailed > 0 ) && ( UserLogHome.getLoginErrorsByAccessCode( attempt, nIntervalMinutes ) == ( nMaxFailed * GLOBAL_WARNING_FACTOR ) + 1 ) )
        {
            LOGGER.error( "Back office login: more than {} failures in {} minutes for the access code {} from several addresses",
                    nMaxFailed * GLOBAL_WARNING_FACTOR, nIntervalMinutes, SecurityUtil.logForgingProtect( strAccessCode ) );
        }

        return attempt;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AdminUser login( String strAccessCode, String strUserPassword, HttpServletRequest request ) throws LoginException
    {
        // Test the number of errors during an interval of minutes
        int nMaxFailed = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        int nMaxFailedIp = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX_IP );
        int nIntervalMinutes = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );

        UserLog attempt = null;

        if ( ( ( nMaxFailed > 0 ) || ( nMaxFailedIp > 0 ) ) && ( nIntervalMinutes > 0 ) )
        {
            attempt = reserveAttempt( strAccessCode, request, nMaxFailed, nMaxFailedIp, nIntervalMinutes );
        }

        IPassword pasword = _dao.loadPassword( strAccessCode );

        if ( !pasword.check( strUserPassword ) )
        {
            if ( attempt != null )
            {
                // the attempt stays logged, as a failure
                UserLogHome.updateUserLogStatus( attempt, UserLog.LOGIN_DENIED );
            }

            throw new FailedLoginException( );
        }

        if ( attempt != null )
        {
            // a successful attempt is not a failure
            UserLogHome.removeUserLog( attempt );
            request.removeAttribute( UserLog.ATTRIBUTE_FAILURE_LOGGED );
        }

        if ( pasword.isLegacy( ) )
        {
            // upgrade password storage
            IPassword upgradedPassword = _passwordFactory.getPasswordFromCleartext( strUserPassword );
            _dao.store( strAccessCode, upgradedPassword );
        }

        LuteceDefaultAdminUser user = _dao.load( strAccessCode, this );

        if ( ( user.getPasswordMaxValidDate( ) != null ) && ( user.getPasswordMaxValidDate( ).getTime( ) < new java.util.Date( ).getTime( ) ) )
        {
            _dao.updateResetPassword( user, Boolean.TRUE );
        }

        // Only an active account is renewed: the connection of an expired or disabled account is refused afterwards, it must not be
        // « reactivated » by mail nor have its life time renewed
        AdminUser userStatus = AdminUserHome.findByPrimaryKey( user.getUserId( ) );

        if ( ( userStatus != null ) && userStatus.isStatusActive( ) )
        {
            AdminUserService.updateUserExpirationDate( user );
        }

        return user;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void logout( AdminUser user )
    {
        // Nothing
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AdminUser getAnonymousUser( )
    {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isExternalAuthentication( )
    {
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AdminUser getHttpAuthenticatedUser( HttpServletRequest request )
    {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getLoginPageUrl( )
    {
        return "jsp/admin/AdminLogin.jsp";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getChangePasswordPageUrl( )
    {
        return "jsp/admin/user/ModifyDefaultUserPassword.jsp";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDoLoginUrl( )
    {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDoLogoutUrl( )
    {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getNewAccountPageUrl( )
    {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getViewAccountPageUrl( )
    {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getLostPasswordPageUrl( )
    {
        return CONSTANT_LOST_PASSWORD_URL;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getLostLoginPageUrl( )
    {
        return CONSTANT_LOST_LOGIN_URL;
    }

    /**
     * Not used - Return null always for this module
     * 
     * @param strLastName
     *            The last name
     * @param strFirstName
     *            The first name
     * @param strEmail
     *            The email
     * @see fr.paris.lutece.portal.business.user.authentication.AdminAuthentication#getUserList(String strLastName, String strFirstName, String strEmail )
     * @return null
     */
    @Override
    public Collection<AdminUser> getUserList( String strLastName, String strFirstName, String strEmail )
    {
        return null;
    }

    /**
     * Not used - Return null always for this module
     * 
     * @param strLogin
     *            The login
     * @see fr.paris.lutece.portal.business.user.authentication.AdminAuthentication#getUserPublicData(java.lang.String)
     * @return null
     */
    @Override
    public AdminUser getUserPublicData( String strLogin )
    {
        return null;
    }
}
