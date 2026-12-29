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
package fr.paris.lutece.portal.service.file.implementation;

import fr.paris.lutece.portal.service.util.LoggedName;
import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import java.security.InvalidKeyException;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.portal.service.file.ExpiredLinkException;
import fr.paris.lutece.portal.service.file.IFileDownloadUrlService;
import fr.paris.lutece.portal.service.security.RsaService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.util.url.UrlItem;
import static fr.paris.lutece.portal.service.file.FileService.PARAMETER_VALIDITY_TIME;

import java.security.GeneralSecurityException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;

import fr.paris.lutece.portal.service.file.ExpiredLinkException;
import fr.paris.lutece.portal.service.file.FileService;
import fr.paris.lutece.portal.service.file.IFileDownloadUrlService;
import fr.paris.lutece.portal.service.security.RsaService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.util.url.UrlItem;

/**
 * 
 * DatabaseBlobStoreService.
 * 
 */
@ApplicationScoped
@Named( "defaultFileDownloadService" )
public class DefaultFileDownloadService implements IFileDownloadUrlService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog KEY_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final long serialVersionUID = 1L;

    // parameters
    public static final String PARAMETER_FILE_ID = "file_id";
    public static final String PARAMETER_RESOURCE_ID = "resource_id";
    public static final String PARAMETER_RESOURCE_TYPE = "resource_type";
    public static final String PARAMETER_VALIDITY_TIME = "validity_time";
    public static final String PARAMETER_DATA = "data";
    public static final String PARAMETER_BO = "is_bo";
    private static final String SIDE_BO = "BO";
    private static final String SIDE_FO = "FO";
    public static final String PARAMETER_PROVIDER = "provider";

    // constants
    protected static final String URL_FO = "jsp/site/file/download";
    protected static final String URL_BO = "jsp/admin/file/download";
    private static final String SERVICE_NAME = "DefaultFileDownloadService";
    private static final String DEFAULT_SEPARATOR = "/";
    private String _separator = DEFAULT_SEPARATOR;

    // Keys
    public static final String KEY_LINK_VALIDITY_TIME = "link_validity_time";

    public String getSeparator( )
    {
        return _separator;
    }

    public void setSeparator( String separator )
    {
        _separator = separator;
    }

    /**
     * Build the additionnel data map to provide encryption data
     * 
     * @param strFileId
     * @param strResourceId
     * @param strResourceType
     * @return the map
     */
    public static Map<String, String> buildAdditionnalDatas( String strFileId, String strResourceId, String strResourceType )
    {
        Map<String, String> map = new HashMap<>( );

        map.put( PARAMETER_FILE_ID, strFileId );
        map.put( PARAMETER_RESOURCE_ID, strResourceId );
        map.put( PARAMETER_RESOURCE_TYPE, strResourceType );

        return map;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getFileDownloadUrlFO( String strFileKey, String strFileStorageServiceProviderName )
    {

        return getFileDownloadUrlFO( strFileKey, null, strFileStorageServiceProviderName );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getFileDownloadUrlFO( String strFileKey, Map<String, String> additionnalData, String strFileStorageServiceProviderName )
    {
        StringBuilder sbUrl = new StringBuilder( );

        sbUrl.append( AppPathService.getBaseUrl( null ) );
        sbUrl.append( URL_FO );

        if ( additionnalData == null )
        {
            additionnalData = new HashMap<>( );
        }
        additionnalData.put( PARAMETER_FILE_ID, strFileKey );

        return getEncryptedUrl( sbUrl.toString( ), getDataToEncrypt( additionnalData, false ), strFileStorageServiceProviderName );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getFileDownloadUrlBO( String strFileKey, String strFileStorageServiceProviderName )
    {
        return getFileDownloadUrlBO( strFileKey, null, strFileStorageServiceProviderName );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getFileDownloadUrlBO( String strFileKey, Map<String, String> additionnalData, String strFileStorageServiceProviderName )
    {

        StringBuilder sbUrl = new StringBuilder( );

        sbUrl.append( AppPathService.getBaseUrl( null ) );
        sbUrl.append( URL_BO );

        if ( additionnalData == null )
        {
            additionnalData = new HashMap<>( );
        }
        additionnalData.put( PARAMETER_FILE_ID, strFileKey );

        return getEncryptedUrl( sbUrl.toString( ), getDataToEncrypt( additionnalData, true ), strFileStorageServiceProviderName );
    }

    /**
     * get encrypted url
     * 
     * @param strUrl
     * @param additionnalData
     * 
     * @return the url, null otherwise
     */
    protected String getEncryptedUrl( String strUrl, String dataToEncrypt, String strFileStorageServiceProviderName )
    {
        UrlItem item = new UrlItem( strUrl );

        try
        {
            String idEncrytped = RsaService.encryptRsa( dataToEncrypt );

            item.addParameter( PARAMETER_PROVIDER, strFileStorageServiceProviderName );
            item.addParameter( PARAMETER_DATA, idEncrytped );

            return item.getUrl( );
        }
        catch( GeneralSecurityException e )
        {
            LOGGER.error( "The download URL of a file cannot be encrypted (provider {})", strFileStorageServiceProviderName, e );
            return null;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName( )
    {
        return SERVICE_NAME;
    }

    /**
     * get data to encrypt
     * 
     * @param fileDownloadData
     * @return the map of datas to encrypt in the url
     */
    private String getDataToEncrypt( Map<String, String> additionnalData, boolean bBo )
    {
        StringBuilder sb = new StringBuilder( );
        sb.append( StringUtils.defaultIfEmpty( additionnalData.get( PARAMETER_FILE_ID ), "" ) ).append( _separator );
        sb.append( StringUtils.defaultIfEmpty( additionnalData.get( PARAMETER_RESOURCE_ID ), "" ) ).append( _separator );
        sb.append( StringUtils.defaultIfEmpty( additionnalData.get( PARAMETER_RESOURCE_TYPE ), "" ) ).append( _separator );
        sb.append( calculateEndValidity( ) ).append( _separator );
        // the side the link is issued for: a back office link is not accepted by the public download of the front office
        sb.append( bBo ? SIDE_BO : SIDE_FO );

        return sb.toString( );
    }

    /**
     * get end validity time
     * 
     * @return the end time of url validity
     */
    protected long calculateEndValidity( )
    {
        LocalDateTime endValidity = LocalDateTime.MAX;
        if ( getValidityTime( ) > 0 )
        {
            endValidity = LocalDateTime.now( ).plusMinutes( LINK_VALIDITY_TIME );
        }
        return Timestamp.valueOf( endValidity ).getTime( );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, String> getRequestDataBO( HttpServletRequest request )
    {
        return getRequestData( request );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, String> getRequestDataFO( HttpServletRequest request )
    {
        Map<String, String> fileData = getRequestData( request );

        if ( ( fileData != null ) && Boolean.parseBoolean( fileData.get( PARAMETER_BO ) ) )
        {
            // a link issued for the back office, behind the authentication filter, replayed on the public download
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_FILE_DENIED, SecurityRefusalLog.REASON_BACK_OFFICE_LINK,
                    SecurityRefusalLog.frontOfficeAccount( request ), request, LoggedName.of( fileData.get( FileService.PARAMETER_PROVIDER ) ) );
            return null;
        }

        return fileData;
    }

    /**
     * Gets the data of the file from the encrypted data parameter of the request
     * 
     * @param request
     *            The request
     * @return the map of the data, or null if the data parameter is missing or invalid
     */
    private Map<String, String> getRequestData( HttpServletRequest request )
    {
        String strEncryptedDataParam = request.getParameter( FileService.PARAMETER_DATA );

        if ( StringUtils.isEmpty( strEncryptedDataParam ) )
        {
            return null;
        }

        try
        {
            // the base64 encoded data "=" characters could be escaped 
            String unescapedUrlParam = StringEscapeUtils.unescapeHtml4( strEncryptedDataParam );
            String strDecryptedData = RsaService.decryptRsa( unescapedUrlParam );
            return getDecryptedData( strDecryptedData );
        }
        catch( InvalidKeyException e )
        {
            KEY_ERRORS.errorWithoutMessages( "key", "The private RSA key of the site cannot be used: no file can be downloaded by its link", e );
            return null;
        }
        catch( GeneralSecurityException | IllegalArgumentException | IndexOutOfBoundsException e )
        {
            // the data parameter comes from the request: a forged or truncated value is not an application error
            LOGGER.debug( "Invalid file download data : {}", e.getClass( ).getSimpleName( ) );
            return null;
        }
    }

    /**
     * get map of datas from encrypted url data parameter
     * 
     * @param data
     * @return the map of
     */
    protected Map<String, String> getDecryptedData( String strData )
    {
        String [ ] data = strData.split( _separator );

        if ( data.length < 4 )
        {
            throw new IllegalArgumentException( "Unexpected format of the file download data" );
        }

        Map<String, String> fileData = buildAdditionnalDatas( data [0], data [1], data [2] );
        fileData.put( PARAMETER_VALIDITY_TIME, data [3] );
        // links issued before the side was written (4 fields) are accepted on both sides
        fileData.put( PARAMETER_BO, String.valueOf( ( data.length > 4 ) && SIDE_BO.equals( data [4] ) ) );

        return fileData;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void checkLinkValidity( Map<String, String> fileData ) throws ExpiredLinkException
    {
        LocalDateTime validityTime = new Timestamp( Long.parseLong( fileData.get( PARAMETER_VALIDITY_TIME ) ) ).toLocalDateTime( );

        if ( LocalDateTime.now( ).isAfter( validityTime ) )
        {
            throw new ExpiredLinkException( "Link expired on : " + validityTime.toString( ) );
        }
    }
}
