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
package fr.paris.lutece.portal.service.user.attribute;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;

import javax.imageio.ImageIO;

import fr.paris.lutece.portal.service.util.AppPropertiesService;

import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.attribute.AdminUserField;
import fr.paris.lutece.portal.business.user.attribute.AdminUserFieldFilter;
import fr.paris.lutece.portal.business.user.attribute.AdminUserFieldHome;
import fr.paris.lutece.portal.business.user.attribute.IAttribute;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;

/**
 *
 * AdminUserFieldService
 *
 */
public final class AdminUserFieldService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String PROPERTY_IMAGE_MAX_PIXELS = "lutece.admin.user.attribute.image.maxPixels";
    private static final long DEFAULT_IMAGE_MAX_PIXELS = 25_000_000L;

    // CONSTANTS
    private static final String MESSAGE_NOT_AN_IMAGE = "portal.users.message.attributeImageNotAnImage";
    private static final String CONSTANT_EMPTY_STRING = "";
    private static final String CONSTANT_UNDERSCORE = "_";

    // PARAMETERS
    private static final String PARAMETER_ATTRIBUTE = "attribute";
    private static final String PARAMETER_UPDATE_ATTRIBUTE = "update_attribute";
    private static final AttributeService _attributeService = CDI.current( ).select( AttributeService.class ).get( );

    /**
     * Instantiates a new admin user field service.
     */
    private AdminUserFieldService( )
    {
    }

    /**
     * Check if the user fields are correctly filled
     * 
     * @param request
     *            HttpServletRequest
     * @param locale
     *            locale
     * @return null if there are no problem
     */
    public static String checkUserFields( HttpServletRequest request, Locale locale )
    {
        return checkUserFields( request, locale, null );
    }

    /**
     * Check if the user fields are correctly filled, the button of the error message going back to the screen of the form
     * 
     * @param request
     *            HttpServletRequest
     * @param locale
     *            locale
     * @param strReturnUrl
     *            the URL of the screen of the form, built by the server, opened by the button of the error message when there is no page to go back
     *            to; null to only go back
     * @return null if there are no problem
     */
    public static String checkUserFields( HttpServletRequest request, Locale locale, String strReturnUrl )
    {
        // Specific attributes
        List<IAttribute> listAttributes = _attributeService.getAllAttributesWithoutFields( locale );

        for ( IAttribute attribute : listAttributes )
        {
            if ( attribute.isAttributeImage( ) )
            {
                MultipartHttpServletRequest multipartRequest = (MultipartHttpServletRequest) request;
                var fileItem = multipartRequest.getFile( PARAMETER_ATTRIBUTE + CONSTANT_UNDERSCORE + attribute.getIdAttribute( ) );
                String strUpdateAttribute = request.getParameter( PARAMETER_UPDATE_ATTRIBUTE + CONSTANT_UNDERSCORE + attribute.getIdAttribute( ) );

                if ( attribute.isMandatory( ) && ( strUpdateAttribute != null ) && ( ( fileItem == null ) || ( fileItem.getSize( ) == 0 ) ) )
                {
                    return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP, strReturnUrl );
                }

                if ( ( strUpdateAttribute != null ) && ( fileItem != null ) && ( fileItem.getSize( ) > 0 ) && !isImage( fileItem.get( ) ) )
                {
                    return getNotAnImageMessageUrl( request, attribute, strReturnUrl );
                }
            }
            else
            {
                String value = request.getParameter( PARAMETER_ATTRIBUTE + CONSTANT_UNDERSCORE + attribute.getIdAttribute( ) );

                if ( attribute.isMandatory( ) && ( ( value == null ) || value.equals( CONSTANT_EMPTY_STRING ) ) )
                {
                    return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP, strReturnUrl );
                }
            }
        }

        return null;
    }

    /**
     * Check that the files of the image attributes posted by a form are images
     * 
     * @param request
     *            HttpServletRequest
     * @param locale
     *            locale
     * @param strReturnUrl
     *            the URL of the screen of the form, opened by the button of the error message when there is no page to go back to; null to only go back
     * @return null if there are no problem, the URL of the error message otherwise
     */
    public static String checkUserImageFields( HttpServletRequest request, Locale locale, String strReturnUrl )
    {
        if ( !( request instanceof MultipartHttpServletRequest ) )
        {
            return null;
        }

        MultipartHttpServletRequest multipartRequest = (MultipartHttpServletRequest) request;

        for ( IAttribute attribute : _attributeService.getAllAttributesWithoutFields( locale ) )
        {
            if ( attribute.isAttributeImage( )
                    && ( request.getParameter( PARAMETER_UPDATE_ATTRIBUTE + CONSTANT_UNDERSCORE + attribute.getIdAttribute( ) ) != null ) )
            {
                var fileItem = multipartRequest.getFile( PARAMETER_ATTRIBUTE + CONSTANT_UNDERSCORE + attribute.getIdAttribute( ) );

                if ( ( fileItem != null ) && ( fileItem.getSize( ) > 0 ) && !isImage( fileItem.get( ) ) )
                {
                    return getNotAnImageMessageUrl( request, attribute, strReturnUrl );
                }
            }
        }

        return null;
    }

    /**
     * Tells whether a content is an image that the JDK can read, of reasonable dimensions. Only the header is read: a small file declaring
     * huge dimensions is never decoded (it would take gigabytes of memory).
     * 
     * @param content
     *            the content
     * @return true if the content is an image whose number of pixels does not exceed the property
     *         <code>lutece.admin.user.attribute.image.maxPixels</code> (default 25 000 000)
     */
    public static boolean isImage( byte [ ] content )
    {
        if ( content == null )
        {
            return false;
        }

        long lMaxPixels = AppPropertiesService.getPropertyLong( PROPERTY_IMAGE_MAX_PIXELS, DEFAULT_IMAGE_MAX_PIXELS );

        try ( javax.imageio.stream.ImageInputStream input = ImageIO.createImageInputStream( new ByteArrayInputStream( content ) ) )
        {
            java.util.Iterator<javax.imageio.ImageReader> readers = ( input != null ) ? ImageIO.getImageReaders( input ) : java.util.Collections.emptyIterator( );

            if ( !readers.hasNext( ) )
            {
                return false;
            }

            javax.imageio.ImageReader reader = readers.next( );

            try
            {
                reader.setInput( input, true, true );
                long lPixels = (long) reader.getWidth( 0 ) * reader.getHeight( 0 );

                return ( lPixels > 0 ) && ( lPixels <= lMaxPixels );
            }
            finally
            {
                reader.dispose( );
            }
        }
        catch( IOException | RuntimeException e )
        {
            return false;
        }
    }

    /**
     * Gets the error message of a file that is not an image
     * 
     * @param request
     *            HttpServletRequest
     * @param attribute
     *            the image attribute
     * @param strReturnUrl
     *            the URL of the screen of the form
     * @return the URL of the error message
     */
    private static String getNotAnImageMessageUrl( HttpServletRequest request, IAttribute attribute, String strReturnUrl )
    {
        Object [ ] args = {
                attribute.getTitle( )
        };

        return AdminMessageService.getMessageUrlReturningTo( request, MESSAGE_NOT_AN_IMAGE, args, AdminMessage.TYPE_STOP, strReturnUrl );
    }

    /**
     * Create the user fields
     * 
     * @param user
     *            Adminuser
     * @param request
     *            HttpServletRequest
     * @param locale
     *            locale
     */
    public static void doCreateUserFields( AdminUser user, HttpServletRequest request, Locale locale )
    {
        // Attributes created in the Back-Office
        List<IAttribute> listAttributes = _attributeService.getCoreAttributesWithoutFields( locale );

        for ( IAttribute attribute : listAttributes )
        {
            List<AdminUserField> listUserFields = attribute.getUserFieldsData( request, user );

            for ( AdminUserField userField : listUserFields )
            {
                if ( userField != null )
                {
                    AdminUserFieldHome.create( userField );
                    LOGGER.debug( "User field created for user with id = {} : id = {} ", ( ) ->  user.getUserId( ), ( ) ->  userField.getIdUserField( ) );
                }
            }
        }

        // Attributes associated to the plugins
        CDI.current().select(AdminUserFieldListenerService.class).forEach(
        		adminUserFieldListenerService -> adminUserFieldListenerService.doCreateUserFields( user, request, locale )
        );
    }

    /**
     * Modify the user fields
     * 
     * @param user
     *            AdminUser
     * @param request
     *            HttpServletRequest
     * @param locale
     *            locale
     * @param currentUser
     *            current user
     */
    public static void doModifyUserFields( AdminUser user, HttpServletRequest request, Locale locale, AdminUser currentUser )
    {
        // Attributes created in the Back-Office
        List<IAttribute> listAttributes = _attributeService.getCoreAttributesWithoutFields( locale );
        Map<Integer, List<AdminUserField>> map = new HashMap<>( );

        for ( IAttribute attribute : listAttributes )
        {
            List<AdminUserField> listUserFields = attribute.getUserFieldsData( request, user );

            map.put( attribute.getIdAttribute( ), listUserFields );
        }

        // Remove all user fields
        AdminUserFieldFilter auFieldFilter = new AdminUserFieldFilter( );
        auFieldFilter.setIdUser( user.getUserId( ) );
        AdminUserFieldHome.removeByFilter( auFieldFilter );

        for ( Entry<Integer, List<AdminUserField>> entry : map.entrySet( ) )
        {
            for ( AdminUserField userField : entry.getValue( ) )
            {
                if ( userField != null )
                {
                    AdminUserFieldHome.create( userField );
                }
            }
        }

        // Attributes associated to the plugins
        CDI.current().select(AdminUserFieldListenerService.class).forEach(
        		adminUserFieldListenerService -> adminUserFieldListenerService.doModifyUserFields( user, request, locale, currentUser ));
        
    }

    /**
     * Remove the user fields
     * 
     * @param user
     *            Adminuser
     * @param request
     *            HttpServletRequest
     * @param locale
     *            locale
     */
    public static void doRemoveUserFields( AdminUser user, HttpServletRequest request, Locale locale )
    {
        AdminUserFieldFilter auFieldFilter = new AdminUserFieldFilter( );
        auFieldFilter.setIdUser( user.getUserId( ) );
        AdminUserFieldHome.removeByFilter( auFieldFilter );

        // Attributes associated to the plugins
        CDI.current().select(AdminUserFieldListenerService.class).forEach(
      			adminUserFieldListenerService -> adminUserFieldListenerService.doRemoveUserFields( user, request, locale ));
        
    }

    /**
     * Remove the user fields from a given ID attribute
     * 
     * @param nIdAttribute
     *            the ID attribute
     */
    public static void doRemoveUserFieldsByIdAttribute( int nIdAttribute )
    {
        AdminUserFieldFilter auFieldFilter = new AdminUserFieldFilter( );
        auFieldFilter.setIdAttribute( nIdAttribute );
        AdminUserFieldHome.removeByFilter( auFieldFilter );
    }

    /**
     * Remove the user fields from a given ID attribute field
     * 
     * @param nIdAttributeField
     *            the attribute field ID
     */
    public static void doRemoveUserFieldsByIdField( int nIdAttributeField )
    {
        AdminUserFieldHome.removeUserFieldsFromIdField( nIdAttributeField );
    }

    /**
     * Get the user attribute fields
     * 
     * @param nUserId
     *            the user ID
     * @param locale
     *            the {@link Locale}
     * @return a Map of (ID Attribute, Object). The object could be either a File or a list of {@link AdminUserField}
     */
    public static Map<String, Object> getAdminUserFields( int nUserId, Locale locale )
    {
        List<IAttribute> listAttributes = _attributeService.getAllAttributesWithFields( locale );

        return getAdminUserFields( listAttributes, nUserId, locale );
    }

    /**
     * Get the user attribute fields
     * 
     * @param listAttributes
     *            the list of attributes
     * @param nUserId
     *            the user ID
     * @param locale
     *            the {@link Locale}
     * @return a Map of (ID Attribute, Object). The object could be either a File or a list of {@link AdminUserField}
     */
    public static Map<String, Object> getAdminUserFields( List<IAttribute> listAttributes, int nUserId, Locale locale )
    {
        Map<String, Object> map = new HashMap<>( );

        for ( IAttribute attribute : listAttributes )
        {
            List<AdminUserField> listUserFields = AdminUserFieldHome.selectUserFieldsByIdUserIdAttribute( nUserId, attribute.getIdAttribute( ) );

            if ( attribute.isAttributeImage( ) )
            {
                if ( CollectionUtils.isNotEmpty( listUserFields ) )
                {
                    AdminUserField userField = listUserFields.get( 0 );

                    if ( userField.getFile( ) != null )
                    {
                        map.put( String.valueOf( attribute.getIdAttribute( ) ), userField.getFile( ) );
                    }
                }
            }
            else
            {
                if ( CollectionUtils.isEmpty( listUserFields ) )
                {
                    AdminUserField userField = new AdminUserField( );
                    userField.setValue( StringUtils.EMPTY );
                    listUserFields.add( userField );
                }

                map.put( String.valueOf( attribute.getIdAttribute( ) ), listUserFields );
            }
        }

        return map;
    }

    /**
     * Get the admin user field from a given attribute and a given user ID
     * 
     * @param attribute
     *            a {@link IAttribute}
     * @param nUserId
     *            the user ID
     * @param locale
     *            the {@link Locale}
     * @return either a File (if the attribute is a type img) or a list of {@link AdminUserField}
     */
    public Object getAdminUserField( IAttribute attribute, int nUserId, Locale locale )
    {
        List<AdminUserField> listUserFields = AdminUserFieldHome.selectUserFieldsByIdUserIdAttribute( nUserId, attribute.getIdAttribute( ) );

        if ( attribute.isAttributeImage( ) )
        {
            if ( CollectionUtils.isNotEmpty( listUserFields ) )
            {
                AdminUserField userField = listUserFields.get( 0 );

                if ( userField.getFile( ) != null )
                {
                    return userField.getFile( );
                }
            }
        }
        else
        {
            if ( CollectionUtils.isEmpty( listUserFields ) )
            {
                AdminUserField userField = new AdminUserField( );
                userField.setValue( StringUtils.EMPTY );
                listUserFields.add( userField );
            }

            return listUserFields;
        }

        return null;
    }
}
