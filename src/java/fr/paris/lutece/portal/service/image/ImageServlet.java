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
package fr.paris.lutece.portal.service.image;

import java.io.FileNotFoundException;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import fr.paris.lutece.portal.service.util.AppException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.PathNotFoundException;
import fr.paris.lutece.portal.web.LocalVariables;

import org.apache.commons.lang3.math.NumberUtils;

/**
 * Servlet serving document file resources
 */
public class ImageServlet extends HttpServlet
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog DEFAULT_IMAGE_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final long serialVersionUID = -5713203328367191908L;
    private static final String ERROR_MSG = "ImageServlet error : {}";
    public static final String PARAMETER_RESOURCE_TYPE = "resource_type";
    public static final String PARAMETER_ID = "id";
    private static final String PROPERTY_PATH_IMAGES = "path.images.root";
    private static final String PROPERTY_IMAGE_PAGE_DEFAULT = "image.page.default";
    private static final String MIME_TYPE_IMAGE_PREFIX = "image/";
    private static final String MIME_TYPE_DEFAULT = "application/octet-stream";
    private static final String HEADER_CONTENT_TYPE_OPTIONS = "X-Content-Type-Options";
    private static final String HEADER_CONTENT_SECURITY_POLICY = "Content-Security-Policy";
    private static final String HEADER_CONTENT_DISPOSITION = "Content-Disposition";
    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; style-src 'unsafe-inline'; sandbox";

    /**
     * Processes requests for both HTTP <code>GET</code> and <code>POST</code> methods.
     * 
     * @param request
     *            servlet request
     * @param response
     *            servlet response
     */
    protected void processRequest( HttpServletRequest request, HttpServletResponse response )
    {
        String strResourceId = request.getParameter( PARAMETER_ID );
        String strResourceTypeId = request.getParameter( PARAMETER_RESOURCE_TYPE );

        // Passing the request through thread local variables to keep binary
        // compatibility
        // because the ImageResourceProvider doesn't pass it explicitly. When everything
        // is java8, we could instead use default methods of the interface.
        LocalVariables.setLocal( getServletConfig( ), request, response );

        try
        {
            ImageResource image;

            if ( strResourceId != null )
            {
                // An id that is not a number (or out of the int range) is the id of no image: the default image is sent, as for an unknown id
                int nResourceId = NumberUtils.toInt( strResourceId, -1 );
                image = ( nResourceId >= 0 ) ? ImageResourceManager.getImageResource( strResourceTypeId, nResourceId ) : null;

                // Test the field image value
                if ( getImageExist( image ) )
                {
                    setContentHeaders( response, image.getMimeType( ) );
                    try
                    {
                        OutputStream out = response.getOutputStream( );
                        out.write( image.getImage( ) );
                    }
                    catch( IOException ex )
                    {
                        // the browser closed the connection
                        LOGGER.debug( "The image could not be sent: {}", ex.getClass( ).getName( ) );
                    }
                }
                else
                {
                    ServletContext sc = getServletContext( );
                    String strImageUrl = null;
                    String relativePath= AppPropertiesService.getProperty( PROPERTY_PATH_IMAGES ) + "/" + AppPropertiesService.getProperty( PROPERTY_IMAGE_PAGE_DEFAULT );
					try {
						strImageUrl = AppPathService.getAbsolutePathFromRelativePath( relativePath);
					} catch (PathNotFoundException e) {
						DEFAULT_IMAGE_ERRORS.error( "path", "The default image is not found in path: " + relativePath, e );
						throw new AppException( "Image not found at path: " + relativePath, e, false );
					} 
                    response.setContentType( sc.getMimeType( strImageUrl ) );

                    File file = new File( strImageUrl );
                    response.setContentLength( (int) file.length( ) );

                    try ( FileInputStream in = new FileInputStream( file ) )
                    {
                        OutputStream out = response.getOutputStream( );
                        // Copy the contents of the file to the output stream
                        byte [ ] buf = new byte [ 1024];
                        int count;
                        while ( ( count = in.read( buf ) ) >= 0 )
                        {
                            out.write( buf, 0, count );
                        }

                    }
                    catch( FileNotFoundException ex )
                    {
                        DEFAULT_IMAGE_ERRORS.error( "file", "The default image cannot be read: " + relativePath, ex );
                        throw new AppException( ERROR_MSG, ex, false );
                    }
                    catch( IOException ex )
                    {
                        // the browser closed the connection
                        LOGGER.debug( "The default image could not be sent: {}", ex.getClass( ).getName( ) );
                    }
                }
            }
        }
        finally
        {
        	LocalVariables.remove( );
        }
    }

    /**
     * Set the headers of a stored image. The stored MIME type is only kept for an image, any other content is sent as a file to download, and the
     * browser never runs the content as a page.
     * 
     * @param response
     *            servlet response
     * @param strMimeType
     *            the stored MIME type of the image
     */
    static void setContentHeaders( HttpServletResponse response, String strMimeType )
    {
        response.setHeader( HEADER_CONTENT_TYPE_OPTIONS, "nosniff" );
        response.setHeader( HEADER_CONTENT_SECURITY_POLICY, CONTENT_SECURITY_POLICY );

        if ( ( strMimeType != null ) && strMimeType.trim( ).toLowerCase( ).startsWith( MIME_TYPE_IMAGE_PREFIX ) )
        {
            response.setContentType( strMimeType );
        }
        else
        {
            response.setContentType( MIME_TYPE_DEFAULT );
            response.setHeader( HEADER_CONTENT_DISPOSITION, "attachment" );
        }
    }

    /**
     * Handles the HTTP <code>GET</code> method.
     * 
     * @param request
     *            servlet request
     * @param response
     *            servlet response
     * @throws ServletException
     *             the servlet Exception
     * @throws IOException
     *             the io exception
     */
    @Override
    protected void doGet( HttpServletRequest request, HttpServletResponse response )
    {
        processRequest( request, response );
    }

    /**
     * Handles the HTTP <code>POST</code> method.
     * 
     * @param request
     *            servlet request
     * @param response
     *            servlet response
     * @throws ServletException
     *             the servlet Exception
     * @throws IOException
     *             the io exception
     */
    @Override
    protected void doPost( HttpServletRequest request, HttpServletResponse response )
    {
        processRequest( request, response );
    }

    /**
     * Returns a short description of the servlet.
     * 
     * @return message
     */
    @Override
    public String getServletInfo( )
    {
        return "Servlet serving images content";
    }

    /**
     * Test the existence of an image in the base. If the size of the contents of the field is null or lower or equal 1, nImageLength is with false, otherwise
     * it's true
     * 
     * @param image
     *            The Resource Image
     * @return true if images exist, otherwise return false
     */
    private boolean getImageExist( ImageResource image )
    {
        if ( image != null && image.getImage( ) != null )
        {
            int nImageLength = image.getImage( ).length;

            if ( nImageLength >= 1 )
            {
                return true;
            }
        }

        return false;
    }
}
