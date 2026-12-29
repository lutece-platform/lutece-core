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
package fr.paris.lutece.portal.service.mail;

import fr.paris.lutece.portal.service.daemon.AppDaemonService;
import fr.paris.lutece.portal.service.daemon.Daemon;
import fr.paris.lutece.portal.service.daemon.DaemonRunner;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;

import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;

import jakarta.mail.MessagingException;
import jakarta.mail.NoSuchProviderException;
import jakarta.mail.SendFailedException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.AddressException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * MailSender Daemon
 */
public class MailSenderDaemon extends Daemon
{
    private static final Logger LOGGER = LogManager.getLogger( );
    protected static final String DAEMON_ID = "mailSender";

    private static final RepeatedErrorLog CONNECTION_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final String KEY_SMTP_SERVER = "smtpServer";
    private static final long LOCKED_MAILS_REMINDER_NANOS = Duration.ofDays( 1 ).toNanos( );

    private static final String MESSAGE_ERROR_MAIL = "MailService - Error sending mail : ";
    private static final String MESSAGE_STATUS_FAILED = " - Status [ Failed ] : ";
    private static final String MESSAGE_ERROR_MAIL_MESSAGING = "MailService - Error sending mail (MessagingException): ";
    private static final String PROPERTY_MAIL_HOST = "mail.server";
    private static final String PROPERTY_MAIL_PORT = "mail.server.port";
    private static final String PROPERTY_MAIL_DEAMON_WAITTIME = "mail.daemon.waittime";
    private static final String PROPERTY_MAIL_DEAMON_COUNT = "mail.daemon.count";
    private static final String PROPERTY_MAIL_USERNAME = "mail.username";
    private static final String PROPERTY_MAIL_PASSWORD = "mail.password";
    private static final String PROPERTY_MAIL_DAEMON_RETRYONERROR_WAITTIME = "mail.daemon.retryonerror.waittime";
    private static final String PROPERTY_MAIL_DAEMON_RETRYONERROR_WAITTIME_UNIT = "mail.daemon.retryonerror.waittime.unit";
    private static final int DEFAULT_SMTP_PORT = 25;
    /** The mails that were already locked at the previous run: a mail being sent by another instance is not among them for long */
    private Set<Integer> _setLockedMails = Set.of( );
    /** The locked mails already written, and when */
    private Set<Integer> _setReportedMails = new TreeSet<>( );
    private long _lReportedMails;

    /**
     * {@inheritDoc}
     */
    @Override
    public synchronized void run( )
    {
        Logger logger = LogManager.getLogger( "lutece.mail" );
        String strHost = AppPropertiesService.getProperty( PROPERTY_MAIL_HOST );
        String strUsername = AppPropertiesService.getProperty( PROPERTY_MAIL_USERNAME, null );
        String strPassword = AppPropertiesService.getProperty( PROPERTY_MAIL_PASSWORD, null );
        int nStmpPort = AppPropertiesService.getPropertyInt( PROPERTY_MAIL_PORT, DEFAULT_SMTP_PORT );

        // Initializes a mail session with the SMTP server
        StringBuilder sbLogs = new StringBuilder( );
        IMailQueue queue = getQueue( );

        checkLockedMails( queue );

        if ( queue.size( ) != 0 )
        {
            sbLogs.append( new Date( ).toString( ) );

            try
            {
                sendQueue( strHost, nStmpPort, strUsername, strPassword, queue, logger, sbLogs );
            }
            catch( MessagingException e )
            {
                // the SMTP server cannot be reached (down, refusing, silent until the timeout): the mails stay in the queue, try again later
                // instead of waiting for the next mail or the next run of the daemon (one day by default)
                connectionFailed( e, sbLogs );
            }
            catch( Exception e )
            {
                // without the message of the exception, which may hold an address or a subject
                String strFailure = RepeatedErrorLog.describe( e );
                sbLogs.append( MESSAGE_ERROR_MAIL );
                sbLogs.append( strFailure );
                LOGGER.error( "{} {}", MESSAGE_ERROR_MAIL, strFailure );
            }

            // reset all resource stored in MailAttachmentCacheService
            MailUtil.resetCache( );
            setLastRunLogs( sbLogs.toString( ) );
        }
        else
        {
            sbLogs.append( "\r\nNo mail to send " );
            sbLogs.append( new Date( ).toString( ) );
            logger.debug( sbLogs.toString( ) );
        }
    }

    /**
     * Tells the mails that nobody will send: taken from the queue by an instance stopped since, or not readable
     *
     * @param queue
     *            the mail queue
     */
    private void checkLockedMails( IMailQueue queue )
    {
        Set<Integer> setLocked = new TreeSet<>( queue.getLockedMails( ) );
        Set<Integer> setStuck = new TreeSet<>( setLocked );
        setStuck.retainAll( _setLockedMails );
        _setLockedMails = setLocked;

        long lNow = System.nanoTime( );
        // they stay locked until somebody looks at them: written when they change, then once a day
        if ( !setStuck.isEmpty( ) && ( !setStuck.equals( _setReportedMails ) || lNow - _lReportedMails >= LOCKED_MAILS_REMINDER_NANOS ) )
        {
            LOGGER.warn( "{} mail(s) stay locked in the table core_mail_queue, the oldest is {}: they cannot be read, they are already sent but not removed, "
                    + "or their instance was stopped just before sending them. Check them before unlocking one, it could be sent twice", setStuck.size( ),
                    setStuck.iterator( ).next( ) );
            _lReportedMails = lNow;
        }
        _setReportedMails = setStuck;
    }

    /**
     * Connects to the SMTP server and sends the mails of the queue
     *
     * @param strHost
     *            the SMTP server
     * @param nStmpPort
     *            the SMTP port
     * @param strUsername
     *            the user name, none if blank
     * @param strPassword
     *            the password
     * @param queue
     *            the mail queue
     * @param logger
     *            the mail logger
     * @param sbLogs
     *            the logs of the run
     * @throws MessagingException
     *             if the SMTP server cannot be reached
     */
    protected void sendQueue( String strHost, int nStmpPort, String strUsername, String strPassword, IMailQueue queue, Logger logger,
            StringBuilder sbLogs ) throws MessagingException
    {
        Session session = MailUtil.getMailSession( strHost, nStmpPort, strUsername, strPassword );
        Transport transportSmtp;

        try
        {
            transportSmtp = getTransport( session );
        }
        catch( NoSuchProviderException e )
        {
            // a configuration error, not a connection error: no retry
            LOGGER.error( "No SMTP provider for the session, the mails of the queue are not sent", e );
            return;
        }

        transportSmtp.connect( strHost, nStmpPort, strUsername, strPassword );
        sendMails( transportSmtp, session, queue, logger, sbLogs );
        transportSmtp.close( );
    }

    /**
     * Returns the transport of the mails
     *
     * @param session
     *            the mail session
     * @return the transport
     * @throws NoSuchProviderException
     *             if there is none for the protocol
     */
    protected Transport getTransport( Session session ) throws NoSuchProviderException
    {
        return MailUtil.getTransport( session );
    }

    /**
     * The server cannot be reached, or the connection is lost while sending: tells it, from time to time only as long as it lasts, and tries again later
     */
    private void connectionFailed( MessagingException e, StringBuilder sbLogs )
    {
        String strMessage = MESSAGE_ERROR_MAIL_MESSAGING + MailLog.describe( e );
        sbLogs.append( "\r\n" ).append( strMessage );
        CONNECTION_ERRORS.errorWithoutException( KEY_SMTP_SERVER, strMessage, e );
        scheduleRetry( );
    }

    /**
     * The server has answered for a mail, accepted or refused: the connection works
     */
    private void connectionWorks( )
    {
        long nErrors = CONNECTION_ERRORS.end( KEY_SMTP_SERVER );

        if ( nErrors > 0 )
        {
            LogManager.getLogger( DaemonRunner.LOGGER_PREFIX + DAEMON_ID ).info( "The SMTP server is reached again after {} failed attempt(s) in a row on this instance",
                    nErrors );
        }
    }

    /**
     * Returns the queue of the mails to send
     *
     * @return the mail queue
     */
    protected IMailQueue getQueue( )
    {
        return MailService.getQueue( );
    }

    /**
     * Runs the daemon again after the wait time on error (mail.daemon.retryonerror.waittime)
     */
    protected void scheduleRetry( )
    {
        long nRetryWaitTime = AppPropertiesService.getPropertyLong( PROPERTY_MAIL_DAEMON_RETRYONERROR_WAITTIME, 60L );
        TimeUnit retryWaitTimeUnit = TimeUnit.valueOf( AppPropertiesService.getProperty( PROPERTY_MAIL_DAEMON_RETRYONERROR_WAITTIME_UNIT, "SECONDS" ) );
        AppDaemonService.signalDaemon( DAEMON_ID, nRetryWaitTime, retryWaitTimeUnit );
    }

    private void sendMails( Transport transportSmtp, Session session, IMailQueue queue, Logger logger, StringBuilder sbLogs ) throws MessagingException
    {
        int nWaitTime = AppPropertiesService.getPropertyInt( PROPERTY_MAIL_DEAMON_WAITTIME, 1 );
        int nCount = AppPropertiesService.getPropertyInt( PROPERTY_MAIL_DEAMON_COUNT, 1000 );
        MailItem mail = queue.consume( );
        int count = 0;

        while ( mail != null )
        {
            try
            {
                if ( mail.isUniqueRecipientTo( ) )
                {
                    List<String> listAdressTo = MailUtil.getAllStringAdressOfRecipients( mail.getRecipientsTo( ) );

                    for ( int i = 0; i < listAdressTo.size( ); i++ )
                    {
                        StringBuilder sbLogsLine = new StringBuilder( );
                        // just one recipient by mail
                        mail.setRecipientsTo( listAdressTo.get( i ) );

                        try
                        {
                            sendMail( mail, transportSmtp, session, sbLogsLine );
                        }
                        catch( MessagingException e )
                        {
                            // the mail goes back in the queue for this recipient and the next ones
                            mail.setRecipientsTo( MailUtil.joinRecipients( listAdressTo.subList( i, listAdressTo.size( ) ) ) );
                            throw e;
                        }

                        connectionWorks( );
                        logger.debug( sbLogsLine.toString( ) );
                        sbLogs.append( "\r\n" );
                        sbLogs.append( sbLogsLine );
                    }
                }
                else
                {
                    StringBuilder sbLogsLine = new StringBuilder( );
                    sendMail( mail, transportSmtp, session, sbLogsLine );
                    connectionWorks( );
                    logger.debug( sbLogsLine.toString( ) );
                    sbLogs.append( "\r\n" );
                    sbLogs.append( sbLogsLine );
                }
            }
            catch( RuntimeException e )
            {
                // without the message of the exception, which may hold an address or a subject
                LOGGER.error( "The mail {} of the queue failed and is not sent again, the sending of the next ones waits for the next run", mail.getIdInQueue( ),
                        RepeatedErrorLog.withoutMessages( e ) );
                countFailed( );
                sbLogs.append( "\r\n" ).append( MESSAGE_ERROR_MAIL ).append( RepeatedErrorLog.describe( e ) );
                break;
            }
            catch( MessagingException e )
            {
                // if the connection is dead or not in the connected state
                // we put the mail in the queue before end process
                queue.send( mail );
                connectionFailed( e, sbLogs );
                break;
            }

            // Tempo
            count++;

            if ( ( count % nCount ) == 0 )
            {
                // the next mail is taken from the queue by the next run only: taken here, it would be lost
                transportSmtp.close( );
                AppDaemonService.signalDaemon( DAEMON_ID, nWaitTime, TimeUnit.MILLISECONDS );
                break;
            }

            mail = queue.consume( );
        }
    }

    /**
     * send mail
     * 
     * @param mail
     *            the mail item
     * @param transportSmtp
     *            the smtp transport
     * @param session
     *            the session smtp
     * @param sbLogsLine
     *            the log line
     * @throws MessagingException
     *             See {@link MessagingException}
     */
    private void sendMail( MailItem mail, Transport transportSmtp, Session session, StringBuilder sbLogsLine ) throws MessagingException
    {
        try
        {
            sbLogsLine.append( MailLog.describe( mail ) );

            switch( mail.getFormat( ) )
            {
                case MailItem.FORMAT_HTML:
                    MailUtil.sendMessageHtml( mail, transportSmtp, session );
                    break;
                case MailItem.FORMAT_TEXT:
                    MailUtil.sendMessageText( mail, transportSmtp, session );
                    break;
                case MailItem.FORMAT_MULTIPART_HTML:
                    MailUtil.sendMultipartMessageHtml( mail, transportSmtp, session );
                    break;
                case MailItem.FORMAT_MULTIPART_TEXT:
                    MailUtil.sendMultipartMessageText( mail, transportSmtp, session );
                    break;
                case MailItem.FORMAT_CALENDAR:
                    MailUtil.sendMessageCalendar( mail, transportSmtp, session );
                    break;
                default:
                    break;
            }

            sbLogsLine.append( " - Status [ OK ]" );
            countHandled( "mail(s) sent", 1 );
        }
        catch( SendFailedException | AddressException e )
        {
            // a wrongly formatted address is encountered in the list of recipients
            sbLogsLine.append( MESSAGE_STATUS_FAILED );
            countFailed( );
            String strFailure = MailLog.describe( e );
            sbLogsLine.append( strFailure );
            // without the exception: its message and the ones of its causes hold the addresses
            LOGGER.error( "{} {} : {}", MESSAGE_ERROR_MAIL, MailLog.describe( mail ), strFailure );
        }
        catch( MessagingException e )
        {
            // the connection is dead or not in the connected state: the caller puts the mail back in the queue and logs the error
            countFailed( );
            throw e;
        }
    }
}
