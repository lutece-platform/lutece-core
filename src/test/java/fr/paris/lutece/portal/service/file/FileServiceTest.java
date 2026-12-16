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
package fr.paris.lutece.portal.service.file;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.service.file.implementation.DefaultFileStoreServiceProviderProducer;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminAuthenticationService;
import fr.paris.lutece.portal.service.file.implementation.DefaultFileDownloadService;
import fr.paris.lutece.portal.service.security.UserNotSignedException;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockMultipartItem;
import fr.paris.lutece.test.mocks.TemporaryMultipartItemFactory;
import fr.paris.lutece.util.date.DateUtil;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

/**
 *
 * @author seboo
 */
public class FileServiceTest extends LuteceTestCase
{
    private final List<String> _listStoredFileIds = new ArrayList<>( );

    /**
     * Removes the files stored by the test, the ones it deleted itself included (nothing is left to remove then)
     */
    @AfterEach
    public void removeStoredFiles( )
    {
        for ( String strFileId : _listStoredFileIds )
        {
            FileHome.remove( Integer.parseInt( strFileId ) );
        }
        _listStoredFileIds.clear( );
    }

    /**
     * @param strFileId
     *            the id of a file stored by the test
     * @return the same id, kept to remove the file after the test
     */
    private String stored( String strFileId )
    {
        _listStoredFileIds.add( strFileId );
        return strFileId;
    }

    @Inject
    @Named( "defaultDatabaseFileStoreProvider" )
    private IFileStoreServiceProvider _fileServiceProvider;

    @Inject
    private FileService _fileService;
    
    /**
     * test store Lutece File with deprecated FileService
     * 
     * @throws java.io.UnsupportedEncodingException
     */
    @Test
    public void testStoreFileWithFileService( ) throws UnsupportedEncodingException
    {
        File file = getOneLuteceFile( );
        
        try
        {
            String strFileId = stored( _fileService.getFileStoreServiceProvider( ).storeFile( file ) );

            File storedFile = _fileService.getFileStoreServiceProvider( ).getFile( strFileId );

            assertEquals( file.getTitle( ), storedFile.getTitle( ) );

            // test delete
            _fileService.getFileStoreServiceProvider( ).delete( strFileId );
            storedFile = _fileService.getFileStoreServiceProvider( ).getFile( strFileId );

            assertNull( storedFile );

        }
        catch( FileServiceException e )
        {
            fail( e.getMessage( ) );
        }

    }

    /**
     * A provider only deletes the files it stored: a file of another provider, or a file without origin, is left as it is.
     */
    @Test
    public void testAProviderOnlyDeletesItsOwnFiles( ) throws Exception
    {
        IFileStoreServiceProvider defaultProvider = _fileService.getFileStoreServiceProvider( );
        IFileStoreServiceProvider publicImageProvider = _fileService
                .getFileStoreServiceProvider( DefaultFileStoreServiceProviderProducer.PUBLIC_IMAGE_PROVIDER_NAME );

        String strFileId = stored( defaultProvider.storeFile( getOneLuteceFile( ) ) );
        int nIdFileWithoutOrigin = FileHome.create( getOneLuteceFile( ) );

        try
        {
            publicImageProvider.delete( strFileId );
            assertNotNull( FileHome.findByPrimaryKey( Integer.parseInt( strFileId ) ) );

            defaultProvider.delete( String.valueOf( nIdFileWithoutOrigin ) );
            assertNotNull( FileHome.findByPrimaryKey( nIdFileWithoutOrigin ) );

            defaultProvider.delete( strFileId );
            assertNull( FileHome.findByPrimaryKey( Integer.parseInt( strFileId ) ) );

            // nothing to delete: no error
            defaultProvider.delete( strFileId );
            defaultProvider.delete( "" );
        }
        finally
        {
            FileHome.remove( Integer.parseInt( strFileId ) );
            FileHome.remove( nIdFileWithoutOrigin );
        }
    }

    /**
     * test store Lutece File
     * 
     * @throws java.io.UnsupportedEncodingException
     */
    @Test
    public void testStoreFile( ) throws UnsupportedEncodingException
    {
        File file = getOneLuteceFile( );

        try
        {
            String strFileId = stored( _fileServiceProvider.storeFile( file ) );

            File storedFile = _fileServiceProvider.getFile( strFileId );

            assertEquals( file.getTitle( ), storedFile.getTitle( ) );

            // test delete
            _fileServiceProvider.delete( strFileId );
            storedFile = _fileServiceProvider.getFile( strFileId );

            assertNull( storedFile );

        }
        catch( FileServiceException e )
        {
            fail( e.getMessage( ) );
        }

    }

    /**
     * test store
     * 
     * @throws IOException
     */
    @Test
    public void testStoreBytes( ) throws IOException
    {
        try
        {
            java.io.File file = getOneFile( );
            byte [ ] fileInBytes = FileUtils.readFileToByteArray( file );

            String strFileId = stored( _fileServiceProvider.storeBytes( fileInBytes ) );

            File storedFile = _fileServiceProvider.getFile( strFileId );

            assertEquals( fileInBytes.length, storedFile.getPhysicalFile( ).getValue( ).length );
        }
        catch( FileServiceException e )
        {
            fail( e.getMessage( ) );
        }
    }

    /**
     * test store fileitem
     * 
     * @throws IOException
     */
    @Test
    public void testStoreFileItem( ) throws IOException
    {

        try
        {
            java.io.File file = getOneFile( );
            MultipartItem fileItem = getOneFileItem( file );

            byte [ ] fileInBytes = FileUtils.readFileToByteArray( file );

            String strFileId = stored( _fileServiceProvider.storeFileItem( fileItem ) );

            File storedFile = _fileServiceProvider.getFile( strFileId );

            assertEquals( fileInBytes.length, storedFile.getPhysicalFile( ).getValue( ).length );
        }
        catch( FileServiceException e )
        {
            fail( e.getMessage( ) );
        }
    }

    /**
     * test store fileitem
     * 
     * @throws IOException
     * @throws fr.paris.lutece.portal.service.admin.AccessDeniedException
     * @throws fr.paris.lutece.portal.service.file.ExpiredLinkException
     * @throws fr.paris.lutece.portal.service.security.UserNotSignedException
     */
    @Test
    public void testDownloadFileBO( ) throws IOException, AccessDeniedException, ExpiredLinkException, UserNotSignedException
    {
        File file = getOneLuteceFile( );

        try
        {
            String strFileId = stored( _fileServiceProvider.storeFile( file ) );

            Map<String, String> data = new HashMap<>( );
            data.put( DefaultFileDownloadService.PARAMETER_RESOURCE_ID, "123" );
            data.put( DefaultFileDownloadService.PARAMETER_RESOURCE_TYPE, "TEST" );

            String strUrl = _fileServiceProvider.getFileDownloadUrlBO( strFileId, data );
            assertNotNull( strUrl );

            MockHttpServletRequest request = new MockHttpServletRequest( );
            addUrlParameters( request, strUrl );

            // add mock BO authentication
            registerAdminUserAdmin( request );

            File storedFile = _fileServiceProvider.getFileFromRequestBO( request );

            assertEquals( file.getPhysicalFile( ).getValue( ).length, storedFile.getPhysicalFile( ).getValue( ).length );
        }
        catch( FileServiceException e )
        {
            fail( e.getMessage( ) );
        }

    }

    /**
     * test store fileitem
     * 
     * @throws IOException
     * @throws fr.paris.lutece.portal.service.admin.AccessDeniedException
     * @throws fr.paris.lutece.portal.service.file.ExpiredLinkException
     * @throws fr.paris.lutece.portal.service.security.UserNotSignedException
     */
    @Test
    public void testDownloadFileFO( ) throws IOException, AccessDeniedException, ExpiredLinkException, UserNotSignedException
    {
        File file = getOneLuteceFile( );

        try
        {
            String strFileId = stored( _fileServiceProvider.storeFile( file ) );

            Map<String, String> data = new HashMap<>( );
            data.put( DefaultFileDownloadService.PARAMETER_RESOURCE_ID, "123" );
            data.put( DefaultFileDownloadService.PARAMETER_RESOURCE_TYPE, "TEST" );

            String strUrl = _fileServiceProvider.getFileDownloadUrlFO( strFileId, data );
            assertNotNull( strUrl );

            MockHttpServletRequest request = new MockHttpServletRequest( );
            addUrlParameters( request, strUrl );

            // no authentication

            File storedFile = _fileServiceProvider.getFileFromRequestFO( request );

            assertEquals( file.getPhysicalFile( ).getValue( ).length, storedFile.getPhysicalFile( ).getValue( ).length );
        }
        catch( FileServiceException e )
        {
            fail( e.getMessage( ) );
        }

    }

    /**
     * A link issued for the back office is not accepted by the public download of the front office
     */
    @Test
    public void testBackOfficeLinkRefusedByTheFrontOffice( ) throws Exception
    {
        File file = getOneLuteceFile( );
        String strFileId = stored( _fileServiceProvider.storeFile( file ) );
        String strUrl = _fileServiceProvider.getFileDownloadUrlBO( strFileId, new HashMap<>( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        addUrlParameters( request, strUrl );
        File replayed = null;
        try
        {
            replayed = _fileServiceProvider.getFileFromRequestFO( request );
        }
        catch( FileServiceException | AccessDeniedException e )
        {
            // refused
        }
        assertNull( replayed, "back office link replayed on the front office" );
    }

    /**
     * A missing, forged or truncated data parameter must give an unknown file, not an exception
     * 
     * @throws Exception
     *             should not happen
     */
    @Test
    public void testDownloadFileInvalidData( ) throws Exception
    {
        for ( String strData : new String [ ] {
                null, "", "abc", "a!b", "QUJD"
        } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            if ( strData != null )
            {
                request.addParameter( DefaultFileDownloadService.PARAMETER_DATA, strData );
            }

            assertNull( _fileServiceProvider.getFileFromRequestFO( request ) );
            assertNull( _fileServiceProvider.getFileFromRequestBO( request ) );
        }
    }

    /**
     * get lutece test file
     * 
     * @return a file
     */
    /**
     * Adds to the request the parameters of a download URL, the way
     * URLEncodedUtils.parse( strUrl, UTF-8 ) used to before that class was dropped along with
     * the httpclient dependency it came from.
     *
     * <p>
     * The string is not a query string but a whole URL: splitting it on <code>&amp;</code> and <code>;</code>, the two
     * separators URLEncodedUtils defaulted to, yields a first name carrying the path, then the parameters. Only
     * <code>data</code> matters, the code under test reading everything it needs from it. An URL built before
     * LUT-33153 joined its parameters with the entity <code>&amp;#38;</code>, which this split also handles.
     * </p>
     *
     * @param request
     *            The request to fill
     * @param strUrl
     *            The download URL
     */
    private static void addUrlParameters( MockHttpServletRequest request, String strUrl )
    {
        for ( String strToken : strUrl.split( "[&;]" ) )
        {
            if ( strToken.isEmpty( ) )
            {
                continue;
            }

            int nEquals = strToken.indexOf( '=' );

            if ( nEquals < 0 )
            {
                // a token without '=' had a null value, which the request would reject
                continue;
            }

            request.addParameter( decode( strToken.substring( 0, nEquals ) ), decode( strToken.substring( nEquals + 1 ) ) );
        }
    }

    /**
     * URL decodes a parameter name or value in UTF-8.
     *
     * @param strValue
     *            The value to decode
     * @return The decoded value
     */
    private static String decode( String strValue )
    {
        try
        {
            return URLDecoder.decode( strValue, "UTF-8" );
        }
        catch( UnsupportedEncodingException e )
        {
            throw new IllegalStateException( e );
        }
    }

    private File getOneLuteceFile( ) throws UnsupportedEncodingException
    {
        File file = new File( );
        file.setTitle( "test" );
        file.setDateCreation( DateUtil.formatTimestamp( "1/1/2000", Locale.FRANCE ) );
        file.setExtension( "txt" );
        file.setMimeType( "text/plain" );
        file.setSize( 12 );

        PhysicalFile physicalFile = new PhysicalFile( );
        physicalFile.setIdPhysicalFile( 1 );
        physicalFile.setValue( "some content".getBytes( "UTF-8" ) );

        file.setPhysicalFile( physicalFile );

        return file;
    }

    /**
     * get java.io.file
     * 
     * @return the file
     * @throws IOException
     */
    private java.io.File getOneFile( ) throws IOException
    {
        java.io.File file = java.io.File.createTempFile( "test", "txt" );

        FileWriter fileWriter = new FileWriter( file.getPath( ), true );
        PrintWriter printWriter = new PrintWriter( fileWriter );

        printWriter.print( "some content" );
        printWriter.close( );

        return file;
    }

    /**
     * get test FileItem
     * 
     * @return the file
     */
    private MultipartItem getOneFileItem( java.io.File file ) throws IOException
    {
        MockMultipartItem fileItem = TemporaryMultipartItemFactory.create( file.getName( ), "text/plain", file.getPath( ) );

        fileItem.getOutputStream( ).write( FileUtils.readFileToByteArray( file ) );

        return fileItem;
    }

    /**
     * register admin adminUser for tests
     * 
     * @param request
     * @throws AccessDeniedException
     * @throws UserNotSignedException
     */
    private void registerAdminUserAdmin( HttpServletRequest request ) throws AccessDeniedException, UserNotSignedException
    {
        AdminUser adminUser = new AdminUser( );
        adminUser.setAccessCode( "admin" );
        adminUser.setLastName( "test" );
        adminUser.setStatus( 0 );
        adminUser.setUserLevel( 0 );

        AdminAuthenticationService.getInstance( ).registerUser( request, adminUser );
    }

    /**
     * An unknown provider is found as empty, without exception (a download link naming it shows a message, nothing logged as an error);
     * getFileStoreServiceProvider keeps throwing
     */
    @Test
    public void testFindUnknownProvider( )
    {
        assertTrue( _fileService.findFileStoreServiceProvider( "junitUnknownProvider" ).isEmpty( ) );
        assertTrue( _fileService.findFileStoreServiceProvider( null ).isPresent( ), "default provider" );
        assertThrows( fr.paris.lutece.portal.service.util.AppException.class,
                ( ) -> _fileService.getFileStoreServiceProvider( "junitUnknownProvider" ) );
    }
}
