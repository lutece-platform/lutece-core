/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.portal.service.upload;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;

/**
 * The temporary files of the multipart requests of the front office (handler writing the uploaded files to the temporary directory). A file
 * may be kept by the page for the next requests (e.g. a form keeps it in session until it is sent), so it is not deleted at the end of the
 * request: it is attached to the session and deleted when the session ends (expiry, logout). Without session, it is deleted at once. A file
 * already deleted by its owner (e.g. genericattributes when the form is sent) is skipped.
 */
public final class SessionTemporaryFiles implements HttpSessionBindingListener, Serializable
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final long serialVersionUID = 1L;
    private static final String ATTRIBUTE_TEMPORARY_FILES = "lutece.upload.sessionTemporaryFiles";

    private final List<MultipartItem> _listItems = java.util.Collections.synchronizedList( new ArrayList<>( ) );

    private SessionTemporaryFiles( )
    {
    }

    /**
     * Takes care of the temporary files of a request at its end: attached to the session, or deleted if the request has no session
     *
     * @param request
     *            the request (a multipart request or not)
     */
    public static void afterRequest( HttpServletRequest request )
    {
        if ( !( request instanceof MultipartHttpServletRequest ) )
        {
            return;
        }

        List<MultipartItem> listTemporary = new ArrayList<>( );

        for ( Map.Entry<String, List<MultipartItem>> entry : ( (MultipartHttpServletRequest) request ).getFileListMap( ).entrySet( ) )
        {
            for ( MultipartItem item : entry.getValue( ) )
            {
                if ( item instanceof TemporaryFileMultipartItem )
                {
                    listTemporary.add( item );
                }
            }
        }

        if ( listTemporary.isEmpty( ) )
        {
            return;
        }

        HttpSession session = request.getSession( false );

        if ( session == null )
        {
            delete( listTemporary );
            return;
        }

        try
        {
            synchronized( session.getId( ).intern( ) )
            {
                SessionTemporaryFiles files = (SessionTemporaryFiles) session.getAttribute( ATTRIBUTE_TEMPORARY_FILES );

                if ( files == null )
                {
                    files = new SessionTemporaryFiles( );
                    files._listItems.addAll( listTemporary );
                    // bound once: valueUnbound is then called only when the session ends (the files are on the disk of this instance, the
                    // object is not set again for a shared session store)
                    session.setAttribute( ATTRIBUTE_TEMPORARY_FILES, files );
                }
                else
                {
                    files._listItems.addAll( listTemporary );
                }
            }
        }
        catch( IllegalStateException e )
        {
            // session invalidated during the request
            delete( listTemporary );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void valueUnbound( HttpSessionBindingEvent event )
    {
        // end of the session (expiry, invalidation) or removal of the attribute
        synchronized( _listItems )
        {
            delete( _listItems );
            _listItems.clear( );
        }
    }

    /**
     * @return the number of files attached (tests)
     */
    int size( )
    {
        return _listItems.size( );
    }

    static SessionTemporaryFiles get( HttpSession session )
    {
        return (SessionTemporaryFiles) session.getAttribute( ATTRIBUTE_TEMPORARY_FILES );
    }

    private static void delete( List<MultipartItem> listItems )
    {
        for ( MultipartItem item : listItems )
        {
            try
            {
                item.delete( );
            }
            catch( IOException e )
            {
                LOGGER.error( "Unable to delete the temporary file of the upload {}", item.getName( ), e );
            }
        }
    }
}
