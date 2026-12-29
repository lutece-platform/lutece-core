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
package fr.paris.lutece.portal.web.download;

import fr.paris.lutece.portal.service.admin.AdminAuthenticationService;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import java.io.IOException;
import java.io.OutputStream;

import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.file.ExpiredLinkException;
import fr.paris.lutece.portal.service.file.FileService;
import fr.paris.lutece.portal.service.file.FileServiceException;
import fr.paris.lutece.portal.service.file.IFileStoreServiceProvider;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.message.SiteMessageService;
import fr.paris.lutece.portal.service.security.UserNotSignedException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.portal.web.PortalJspBean;

public abstract class AbstractDownloadServlet extends HttpServlet
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog STORE_FAILURES = new RepeatedErrorLog( LOGGER );
    private static final long serialVersionUID = 6622358100579620819L;
    private static final String MESSAGE_UNKNOWN_PROVIDER = "portal.file.download.provider.unknown";
    private static final String MESSAGE_UNKNOWN_FILE = "portal.file.download.file.unknown";
    private static final String MESSAGE_ACCESS_DENIED = "portal.file.download.access.denied";
    private static final String MESSAGE_EXPIRED_LINK = "portal.file.download.link.expired";
    private static final String MESSAGE_UNAVAILABLE_FILE = "portal.file.download.file.unavailable";

    /**
     * Writes a file that could not be given. The message of the exception is never written: it may hold an address with a key, or the name of the file.
     *
     * @param strProvider
     *            the registered name of the provider
     * @param e
     *            the exception
     */
    private static void logFailure( String strProvider, FileServiceException e )
    {
        Integer nCode = e.getResponseCode( );

        if ( isClientError( nCode ) )
        {
            // unknown, removed or refused file: a visitor can cause it at will
            LOGGER.debug( "The file store provider {} refused to give a file: response code {}", strProvider, nCode );
        }
        else
        {
            STORE_FAILURES.errorWithoutException( strProvider, "The file store provider " + strProvider + " could not give a file: "
                    + ( nCode == null ? "" : "response code " + nCode + ", " ) + RepeatedErrorLog.describe( e ), e );
        }
    }

    private static boolean isRefusal( Integer nCode )
    {
        // a status 401 refuses the credentials of the site, not the user: it is a failure of the store
        return ( nCode != null ) && ( nCode == HttpServletResponse.SC_FORBIDDEN );
    }

    /**
     * Writes a file that is not allowed to the user, or whose link is expired
     *
     * @param request
     *            the request
     * @param strProvider
     *            the registered name of the provider
     * @param strReason
     *            the reason
     */
    private void logRefusal( HttpServletRequest request, String strProvider, String strReason )
    {
        String strAccount = SecurityRefusalLog.frontOfficeAccount( request );

        if ( isFromBo( ) )
        {
            AdminUser user = AdminAuthenticationService.getInstance( ).getRegisteredUser( request );
            strAccount = ( user == null ) ? null : user.getAccessCode( );
        }

        SecurityRefusalLog.log( SecurityRefusalLog.EVENT_FILE_DENIED, strReason, strAccount, request, strProvider );
    }

    private static boolean isClientError( Integer nCode )
    {
        return ( nCode != null ) && ( nCode >= HttpServletResponse.SC_BAD_REQUEST ) && ( nCode < HttpServletResponse.SC_INTERNAL_SERVER_ERROR );
    }

    /**
     * Gives the message shown to the visitor when a file is not given: never the message of the exception, which is technical and may hold an address. A
     * provider that has a message for the visitor gives its i18n key with {@link FileServiceException#getI18nMessageKey()}.
     *
     * @param e
     *            the exception
     * @return the i18n key of the message
     */
    private static String getMessageKey( Exception e )
    {
        if ( e instanceof ExpiredLinkException )
        {
            return MESSAGE_EXPIRED_LINK;
        }

        if ( e instanceof FileServiceException fileServiceException )
        {
            String strKey = fileServiceException.getI18nMessageKey( );

            if ( ( strKey != null ) && !I18nService.getLocalizedString( strKey, I18nService.getDefaultLocale( ) ).isEmpty( ) )
            {
                return strKey;
            }

            return isClientError( fileServiceException.getResponseCode( ) ) ? MESSAGE_UNKNOWN_FILE : MESSAGE_UNAVAILABLE_FILE;
        }

        return MESSAGE_ACCESS_DENIED;
    }

    @Override
    protected void doGet( HttpServletRequest request, HttpServletResponse response ) throws ServletException, IOException
    {
        File file = null;
        IFileStoreServiceProvider fileStoreServiceProvider = findFileStoreServiceProvider( request.getParameter( FileService.PARAMETER_PROVIDER ) );

        try
        {
            if ( fileStoreServiceProvider == null )
            {
                SiteMessageService.setMessage( request, MESSAGE_UNKNOWN_PROVIDER );
            }
            else
            {

                try
                {
                    if ( isFromBo( ) )
                    {
                        file = fileStoreServiceProvider.getFileFromRequestBO( request );
                    }
                    else
                    {
                        file = fileStoreServiceProvider.getFileFromRequestFO( request );
                    }
                }
                catch( AccessDeniedException | ExpiredLinkException ex )
                {
                    logRefusal( request, fileStoreServiceProvider.getName( ),
                            ex instanceof ExpiredLinkException ? SecurityRefusalLog.REASON_EXPIRED_LINK : SecurityRefusalLog.REASON_NOT_ALLOWED );
                    SiteMessageService.setMessage( request, getMessageKey( ex ) );
                }
                catch( UserNotSignedException e )
                {
                    response.sendRedirect( response.encodeRedirectURL( PortalJspBean.redirectLogin( request ) ) );
                    return;
                }
                catch( FileServiceException e )
                {
                    if ( isRefusal( e.getResponseCode( ) ) )
                    {
                        logRefusal( request, fileStoreServiceProvider.getName( ), SecurityRefusalLog.REASON_NOT_ALLOWED );
                    }
                    else
                    {
                        logFailure( fileStoreServiceProvider.getName( ), e );
                    }
                    SiteMessageService.setMessage( request, getMessageKey( e ) );
                }
            }

            if ( file == null || file.getPhysicalFile( ) == null )
            {
                SiteMessageService.setMessage( request, MESSAGE_UNKNOWN_FILE );
            }

        }
        catch( SiteMessageException e )
        {
            response.sendRedirect( AppPathService.getSiteMessageUrl( request ) );
            return;
        }

        if ( file != null )
        {
            // send the file
            response.setContentType( file.getMimeType( ) );
            response.setHeader( "Content-Disposition", fr.paris.lutece.util.http.ContentDisposition.attachment( file.getTitle( ) ) );
            OutputStream outputStream = response.getOutputStream( );
            outputStream.write( file.getPhysicalFile( ).getValue( ) );
        }
    }

    protected abstract boolean isFromBo( );

    /**
     * Finds the file store service provider of the request
     *
     * @param strProviderName
     *            the name of the provider, or null for the default one
     * @return the provider, or null if there is no such provider (the user gets the message of an unknown provider)
     */
    private static IFileStoreServiceProvider findFileStoreServiceProvider( String strProviderName )
    {
        IFileStoreServiceProvider provider = CDI.current( ).select( FileService.class ).get( ).findFileStoreServiceProvider( strProviderName )
                .orElse( null );

        if ( provider == null )
        {
            LOGGER.debug( "No file store service provider named {}", strProviderName );
        }

        return provider;
    }
}
