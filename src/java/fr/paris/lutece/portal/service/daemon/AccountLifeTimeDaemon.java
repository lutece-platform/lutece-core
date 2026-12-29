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
package fr.paris.lutece.portal.service.daemon;

import jakarta.servlet.http.HttpServletRequest;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.sql.Timestamp;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.parameter.DefaultUserParameterHome;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.mail.MailService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.template.DatabaseTemplateService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.l10n.LocaleService;
import fr.paris.lutece.util.date.DateUtil;
import fr.paris.lutece.util.html.HtmlTemplate;

/**
 * Daemon to anonymize admin users
 */
public class AccountLifeTimeDaemon extends Daemon
{
    private static final Logger CLASS_LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog ALERT_ERRORS = new RepeatedErrorLog( CLASS_LOGGER );
    private static final Logger LOGGER = LogManager.getLogger( DaemonRunner.LOGGER_PREFIX + "accountLifeTimeDaemon" );
    private static final String MESSAGE_DAEMON_NAME = "AccountLifeTimeDaemon - ";
    private static final String MESSAGE_LOG_DAEMON_NAME = "AccountLifeTimeDaemon - {}";
    private static final String MESSAGE_NO_TEXT = "No next alert to send";
    private static final String MESSAGE_EXPIRED = "No expired passwords";
    private static final String MESSAGE_NO_NOTIF = "Expired passwords notification deactivated, skipping";
    private static final String MESSAGE_EXPIRED_USER = "No expired admin user found";
    private static final String MESSAGE_NO_RESYNC = "No account life time to resynchronize from last login";
    private static final String MESSAGE_RESYNC_DISABLED = "Account life time not set, skipping resynchronization from last login";
    // Datastore keys of the advanced security parameters, as written by the admin users management screen
    private static final String CONSTANT_ADVANCED_PARAMS = "core.advanced_parameters.";
    private static final String PARAMETER_TIME_BEFORE_ALERT_ACCOUNT = AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT;
    private static final String PARAMETER_NB_ALERT_ACCOUNT = AdminUserService.DSKEY_NB_ALERT_ACCOUNT;
    private static final String PARAMETER_TIME_BETWEEN_ALERTS_ACCOUNT = AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT;
    private static final String PARAMETER_NOTIFY_USER_PASSWORD_EXPIRED = AdminUserService.DSKEY_NOTIFY_USER_PASSWORD_EXPIRED;
    private static final String PARAMETER_EXPIRED_ALERT_MAIL_SENDER = CONSTANT_ADVANCED_PARAMS + "expired_alert_mail_sender";
    private static final String PARAMETER_EXPIRED_ALERT_MAIL_SUBJECT = CONSTANT_ADVANCED_PARAMS + "expired_alert_mail_subject";
    private static final String PARAMETER_FIRST_ALERT_MAIL_SENDER = CONSTANT_ADVANCED_PARAMS + "first_alert_mail_sender";
    private static final String PARAMETER_FIRST_ALERT_MAIL_SUBJECT = CONSTANT_ADVANCED_PARAMS + "first_alert_mail_subject";
    private static final String PARAMETER_OTHER_ALERT_MAIL_SENDER = CONSTANT_ADVANCED_PARAMS + "other_alert_mail_sender";
    private static final String PARAMETER_OTHER_ALERT_MAIL_SUBJECT = CONSTANT_ADVANCED_PARAMS + "other_alert_mail_subject";
    private static final String PARAMETER_PASSWORD_EXPIRED_MAIL_SENDER = CONSTANT_ADVANCED_PARAMS + "password_expired_mail_sender";
    private static final String PARAMETER_PASSWORD_EXPIRED_MAIL_SUBJECT = CONSTANT_ADVANCED_PARAMS + "password_expired_mail_subject";
    private static final String PARAMETER_CORE_EXPIRATION_MAIL = "core_expiration_mail";
    private static final String PARAMETER_CORE_FIRST_ALERT_MAIL = "core_first_alert_mail";
    private static final String PARAMETER_CORE_OTHER_ALERT_MAIL = "core_other_alert_mail";
    private static final String PARAMETER_CORE_PASSWORD_EXPIRED_ALERT_MAIL = "core_password_expired";
    private static final String MARK_LAST_NAME = "last_name";
    private static final String MARK_FIRST_NAME = "first_name";
    private static final String MARK_DATE_VALID = "date_valid";
    private static final String MARK_URL = "url";
    private static final String PROPERTY_PROD_URL = "init.webapp.prod.url";
    private static final String JSP_URL_REACTIVATE_ACCOUNT = "jsp/admin/user/ReactivateAccount.jsp";

    /**
     * {@inheritDoc}
     */
    @Override
    public void run( )
    {
        StringBuilder sbResult = new StringBuilder( );
        Timestamp currentTimestamp = new Timestamp( new java.util.Date( ).getTime( ) );

        // We first resynchronize the life time of the accounts whose expiration date is reached or close, from their last login date
        runResyncAccountLifeTime( currentTimestamp, sbResult );

        // We then set as expirated user that have reached their life time limit
        runSetExpiredUser( currentTimestamp, sbResult );

        // We send first alert to users
        runExpiringUserAlert( currentTimestamp, sbResult );

        // We send other alert to users
        runOtherUserAlert( currentTimestamp, sbResult );

        // We notify users with expired passwords
        runExpiredPassword( currentTimestamp, sbResult );

        setLastRunLogs( sbResult.toString( ) );
    }

    /**
     * Resynchronize the account max valid date of the users from their last login date. The max valid date stored in database is only extended by the
     * default authentication module : with an external authentication module (SSO, LDAP...) only the last login date is updated, so active users would
     * expire. For each user whose stored max valid date is reached or will be reached before the first alert is sent, the max valid date is recomputed as
     * last login date + account life time. If this new date is in the future, it is stored, the alerts counter is reset and the user is reactivated if
     * the daemon had expired it. Users that never logged in or that did not log in for more than the account life time are not modified and expire
     * normally.
     * 
     * @param currentTimestamp
     *            The current time
     * @param sbResult
     *            The daemon logs
     */
    private void runResyncAccountLifeTime( Timestamp currentTimestamp, StringBuilder sbResult )
    {
        int nbMonthsAccountValid = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME );

        if ( nbMonthsAccountValid <= 0 )
        {
            LOGGER.debug( MESSAGE_LOG_DAEMON_NAME, MESSAGE_RESYNC_DISABLED );
            sbResult.append( MESSAGE_DAEMON_NAME + MESSAGE_RESYNC_DISABLED + "\n" );
            return;
        }

        long nbDaysBeforeFirstAlert = Math.max( 0L, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT ) );
        Timestamp maxValidDate = new Timestamp( currentTimestamp.getTime( ) + DateUtil.convertDaysInMiliseconds( nbDaysBeforeFirstAlert ) );
        List<AdminUser> listUsers = AdminUserHome.getUsersWithLifeTimeToResync( maxValidDate );
        List<Integer> listIdReactivatedUsers = new ArrayList<>( );
        int nbResyncedUsers = 0;

        for ( AdminUser user : listUsers )
        {
            Timestamp newMaxValidDate = AdminUserService.getAccountMaxValidDate( user.getDateLastLogin( ) );

            if ( ( newMaxValidDate != null ) && newMaxValidDate.after( currentTimestamp ) && newMaxValidDate.after( user.getAccountMaxValidDate( ) ) )
            {
                AdminUserHome.updateUserExpirationDate( user.getUserId( ), newMaxValidDate );
                nbResyncedUsers++;

                if ( user.getRealStatus( ) == AdminUser.EXPIRED_CODE )
                {
                    listIdReactivatedUsers.add( user.getUserId( ) );
                }
            }
        }

        if ( !listIdReactivatedUsers.isEmpty( ) )
        {
            AdminUserHome.updateUserStatus( listIdReactivatedUsers, AdminUser.ACTIVE_CODE );
        }

        if ( nbResyncedUsers > 0 )
        {
            StringBuilder sbLogs = new StringBuilder( );
            sbLogs.append( MESSAGE_DAEMON_NAME );
            sbLogs.append( nbResyncedUsers );
            sbLogs.append( " account(s) life time resynchronized from last login, " );
            sbLogs.append( listIdReactivatedUsers.size( ) );
            sbLogs.append( " expired account(s) reactivated" );
            countHandled( "account(s) resynchronized", nbResyncedUsers );
            countHandled( "expired account(s) reactivated", listIdReactivatedUsers.size( ) );
            LOGGER.debug( "runResyncAccountLifeTime: {}", sbLogs );
            sbResult.append( sbLogs.toString( ) );
            sbResult.append( "\n" );
        }
        else
        {
            LOGGER.debug( MESSAGE_LOG_DAEMON_NAME, MESSAGE_NO_RESYNC );
            sbResult.append( MESSAGE_DAEMON_NAME + MESSAGE_NO_RESYNC + "\n" );
        }
    }

    private void runSetExpiredUser( Timestamp currentTimestamp, StringBuilder sbResult )
    {
        // The daemon runs on every instance: each user is expired, and mailed, by the instance whose update changes it only
        List<Integer> accountsToSetAsExpired = AdminUserHome.getIdUsersWithExpiredLifeTimeList( currentTimestamp ).stream( )
                .filter( nIdUser -> AdminUserHome.updateUserStatusIfLower( nIdUser, AdminUser.EXPIRED_CODE ) ).collect( Collectors.toList( ) );
        if ( CollectionUtils.isNotEmpty( accountsToSetAsExpired ) )
        {
            int nbAccountToExpire = accountsToSetAsExpired.size( );
            String strBody = DatabaseTemplateService.getTemplateFromKey( PARAMETER_CORE_EXPIRATION_MAIL );

            String defaultUserParameter = DefaultUserParameterHome.findByKey( PARAMETER_EXPIRED_ALERT_MAIL_SENDER );
            String strSender = ( defaultUserParameter == null ) ? StringUtils.EMPTY : defaultUserParameter;

            defaultUserParameter = DefaultUserParameterHome.findByKey( PARAMETER_EXPIRED_ALERT_MAIL_SUBJECT );

            String strSubject = ( defaultUserParameter == null ) ? StringUtils.EMPTY : defaultUserParameter;

            sendMailAlerts( accountsToSetAsExpired, "expiration", strBody, strSender, strSubject );

            StringBuilder sbLogs = new StringBuilder( );
            sbLogs.append( MESSAGE_DAEMON_NAME );
            sbLogs.append( Integer.toString( nbAccountToExpire ) );
            sbLogs.append( " account(s) have expired" );
            countHandled( "account(s) expired", nbAccountToExpire );
            LOGGER.debug( "runSetExpiredUser: {}", sbLogs );
            sbResult.append( sbLogs.toString( ) );
            sbResult.append( "\n" );
        }
        else
        {
            LOGGER.debug( MESSAGE_LOG_DAEMON_NAME, MESSAGE_EXPIRED_USER );
            sbResult.append( MESSAGE_DAEMON_NAME + MESSAGE_EXPIRED_USER );
        }
    }

    private void runExpiringUserAlert( Timestamp currentTimestamp, StringBuilder sbResult )
    {
        long nbDaysBeforeFirstAlert = AdminUserService.getIntegerSecurityParameter( PARAMETER_TIME_BEFORE_ALERT_ACCOUNT );

        if ( nbDaysBeforeFirstAlert <= 0 )
        {
            LOGGER.debug( MESSAGE_LOG_DAEMON_NAME, MESSAGE_NO_NOTIF );
            sbResult.append( MESSAGE_DAEMON_NAME + MESSAGE_NO_NOTIF );
        }
        else
        {
            Timestamp firstAlertMaxDate = new Timestamp( currentTimestamp.getTime( ) + DateUtil.convertDaysInMiliseconds( nbDaysBeforeFirstAlert ) );
            List<Integer> userIdListToSendFirstAlert = AdminUserHome.getIdUsersToSendFirstAlert( firstAlertMaxDate ).stream( )
                    .filter( AdminUserHome::updateFirstAlert ).collect( Collectors.toList( ) );

            if ( CollectionUtils.isNotEmpty( userIdListToSendFirstAlert ) )
            {
                String strBody = DatabaseTemplateService.getTemplateFromKey( PARAMETER_CORE_FIRST_ALERT_MAIL );

                String defaultUserParameter = DefaultUserParameterHome.findByKey( PARAMETER_FIRST_ALERT_MAIL_SENDER );
                String strSender = ( defaultUserParameter == null ) ? StringUtils.EMPTY : defaultUserParameter;

                defaultUserParameter = DefaultUserParameterHome.findByKey( PARAMETER_FIRST_ALERT_MAIL_SUBJECT );

                String strSubject = ( defaultUserParameter == null ) ? StringUtils.EMPTY : defaultUserParameter;

                int nbFirstAlertSent = sendMailAlerts( userIdListToSendFirstAlert, "first", strBody, strSender, strSubject );

                StringBuilder sbLogs = new StringBuilder( );
                sbLogs.append( MESSAGE_DAEMON_NAME );
                sbLogs.append( Integer.toString( nbFirstAlertSent ) );
                sbLogs.append( " first alert(s) have been sent" );
                countHandled( "first alert(s)", nbFirstAlertSent );
                LOGGER.debug( sbLogs );
                sbResult.append( sbLogs.toString( ) );
                sbResult.append( "\n" );
            }
            else
            {
                LOGGER.debug( "AccountLifeTimeDaemon - No first alert to send" );
                sbResult.append( "AccountLifeTimeDaemon - No first alert to send\n" );
            }
        }
    }

    private void runOtherUserAlert( Timestamp currentTimestamp, StringBuilder sbResult )
    {
        int maxNumberOfAlerts = AdminUserService.getIntegerSecurityParameter( PARAMETER_NB_ALERT_ACCOUNT );
        int nbDaysBetweenAlerts = AdminUserService.getIntegerSecurityParameter( PARAMETER_TIME_BETWEEN_ALERTS_ACCOUNT );
        long nbDaysBeforeFirstAlert = AdminUserService.getIntegerSecurityParameter( PARAMETER_TIME_BEFORE_ALERT_ACCOUNT );
        Timestamp timeBetweenAlerts = new Timestamp( DateUtil.convertDaysInMiliseconds( nbDaysBetweenAlerts ) );

        if ( ( maxNumberOfAlerts <= 0 ) || ( nbDaysBetweenAlerts <= 0 ) )
        {
            LOGGER.debug( "AccountLifeTimeDaemon - Other alerts deactivated, skipping" );
            sbResult.append( "AccountLifeTimeDaemon - Other alerts deactivated, skipping\n" );
        }
        else
        {
            Timestamp firstAlertMaxDate = new Timestamp( currentTimestamp.getTime( ) + DateUtil.convertDaysInMiliseconds( nbDaysBeforeFirstAlert ) );
            List<Integer> userIdListToSendNextAlert = AdminUserHome.getIdUsersToSendOtherAlert( firstAlertMaxDate, timeBetweenAlerts, maxNumberOfAlerts )
                    .stream( ).filter( nIdUser -> AdminUserHome.updateOtherAlert( nIdUser, firstAlertMaxDate, timeBetweenAlerts, maxNumberOfAlerts ) )
                    .collect( Collectors.toList( ) );

            if ( CollectionUtils.isNotEmpty( userIdListToSendNextAlert ) )
            {
                String strBody = DatabaseTemplateService.getTemplateFromKey( PARAMETER_CORE_OTHER_ALERT_MAIL );

                String defaultUserParameter = DefaultUserParameterHome.findByKey( PARAMETER_OTHER_ALERT_MAIL_SENDER );
                String strSender = ( defaultUserParameter == null ) ? StringUtils.EMPTY : defaultUserParameter;

                defaultUserParameter = DefaultUserParameterHome.findByKey( PARAMETER_OTHER_ALERT_MAIL_SUBJECT );

                String strSubject = ( defaultUserParameter == null ) ? StringUtils.EMPTY : defaultUserParameter;

                int nbOtherAlertSent = sendMailAlerts( userIdListToSendNextAlert, "next", strBody, strSender, strSubject );

                StringBuilder sbLogs = new StringBuilder( );
                sbLogs.append( MESSAGE_DAEMON_NAME );
                sbLogs.append( Integer.toString( nbOtherAlertSent ) );
                sbLogs.append( " next alert(s) have been sent" );
                countHandled( "next alert(s)", nbOtherAlertSent );
                LOGGER.debug( sbLogs );
                sbResult.append( sbLogs.toString( ) );
            }
            else
            {
                LOGGER.debug( MESSAGE_LOG_DAEMON_NAME, MESSAGE_NO_TEXT );
                sbResult.append( MESSAGE_DAEMON_NAME + MESSAGE_NO_TEXT );
            }
        }
    }

    private void runExpiredPassword( Timestamp currentTimestamp, StringBuilder sbResult )
    {
        if ( AdminUserService.getBooleanSecurityParameter( PARAMETER_NOTIFY_USER_PASSWORD_EXPIRED ) )
        {
            // We notify users with expired passwords
            List<Integer> accountsWithPasswordsExpired = AdminUserHome.getIdUsersWithExpiredPasswordsList( currentTimestamp ).stream( )
                    .filter( AdminUserHome::updateChangePasswordIfNotSet ).collect( Collectors.toList( ) );

            if ( CollectionUtils.isNotEmpty( accountsWithPasswordsExpired ) )
            {
                String strSender = AdminUserService.getSecurityParameter( PARAMETER_PASSWORD_EXPIRED_MAIL_SENDER );
                String strSubject = AdminUserService.getSecurityParameter( PARAMETER_PASSWORD_EXPIRED_MAIL_SUBJECT );
                String strBody = DatabaseTemplateService.getTemplateFromKey( PARAMETER_CORE_PASSWORD_EXPIRED_ALERT_MAIL );

                if ( StringUtils.isNotBlank( strBody ) )
                {
                    sendMailAlerts( accountsWithPasswordsExpired, "password expiration", strBody, strSender, strSubject );
                }

                StringBuilder sbLogs = new StringBuilder( );
                sbLogs.append( MESSAGE_DAEMON_NAME );
                sbLogs.append( Integer.toString( accountsWithPasswordsExpired.size( ) ) );
                sbLogs.append( " user(s) have been notified their password has expired" );
                countHandled( "expired password(s) notified", accountsWithPasswordsExpired.size( ) );
                LOGGER.debug( sbLogs );
                sbResult.append( sbLogs.toString( ) );
                sbResult.append( "\n" );
            }
            else
            {
                LOGGER.debug( MESSAGE_LOG_DAEMON_NAME, MESSAGE_EXPIRED );
                sbResult.append( MESSAGE_DAEMON_NAME + MESSAGE_EXPIRED );
            }
        }
        else
        {
            LOGGER.debug( MESSAGE_LOG_DAEMON_NAME, MESSAGE_NO_NOTIF );
            sbResult.append( MESSAGE_DAEMON_NAME + MESSAGE_NO_NOTIF );
        }
    }

    private int sendMailAlerts( List<Integer> userIdList, String type, String strBody, String strSender, String strSubject )
    {
        int nSent = 0;
        int nFailed = 0;

        for ( Integer nIdUser : userIdList )
        {
            try
            {
                AdminUser user = AdminUserHome.findByPrimaryKey( nIdUser );
                String strUserMail = user.getEmail( );

                if ( StringUtils.isNotBlank( strUserMail ) )
                {
                    Map<String, String> model = new HashMap<>( );
                    addParametersToModel( model, nIdUser );

                    HtmlTemplate template = AppTemplateService.getTemplateFromStringFtl( strBody, user.getLocale( ), model );
                    MailService.sendMailHtml( strUserMail, strSender, strSender, strSubject, template.getHtml( ) );
                    nSent++;
                }
            }
            catch( Exception e )
            {
                nFailed++;
                countFailed( );
                // a wrong template or a mail server that is down fails for all the users
                ALERT_ERRORS.errorWithoutMessages( type, "The " + type + " alert of the admin user " + nIdUser + " could not be sent: " + RepeatedErrorLog.describe( e ), e );
            }
        }

        if ( nFailed == 0 && nSent > 0 )
        {
            ALERT_ERRORS.end( type );
        }

        return nSent;
    }

    /**
     * Gets the URL of the reactivation page given in the mails: built from the URL of the back office
     * ({@link AppPathService#getAdminProdUrl(HttpServletRequest)}), and from init.webapp.prod.url only when no URL is set
     *
     * @return the URL of the reactivation page
     */
    static String getReactivationUrl( )
    {
        String strUrl = AppPathService.getAdminProdUrl( (HttpServletRequest) null );

        if ( strUrl.isEmpty( ) )
        {
            strUrl = AppPropertiesService.getProperty( PROPERTY_PROD_URL, "" );
            strUrl = ( strUrl.isEmpty( ) || strUrl.endsWith( "/" ) ) ? strUrl : ( strUrl + "/" );
        }

        return strUrl + JSP_URL_REACTIVATE_ACCOUNT;
    }

    /**
     * Adds the parameters to model.
     *
     * @param model
     *            the model
     * @param nIdUser
     *            the n id user
     */
    protected void addParametersToModel( Map<String, String> model, Integer nIdUser )
    {
        AdminUser user = AdminUserHome.findByPrimaryKey( nIdUser );

        if ( user.getAccountMaxValidDate( ) != null )
        {
            DateFormat dateFormat = DateFormat.getDateInstance( DateFormat.SHORT, LocaleService.getDefault( ) );

            String accountMaxValidDate = dateFormat.format( new Date( user.getAccountMaxValidDate( ).getTime( ) ) );

            String activationURL = getReactivationUrl( );

            model.put( MARK_DATE_VALID, accountMaxValidDate );
            model.put( MARK_URL, activationURL );
        }

        model.put( MARK_LAST_NAME, user.getLastName( ) );
        model.put( MARK_FIRST_NAME, user.getFirstName( ) );
    }
}
