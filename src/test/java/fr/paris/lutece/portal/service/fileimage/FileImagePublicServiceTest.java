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
package fr.paris.lutece.portal.service.fileimage;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.portal.service.file.IFileStoreServiceProvider;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockMultipartItem;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * The public image resource serves only the images stored through it, never another file of the default store
 */
public class FileImagePublicServiceTest extends LuteceTestCase
{
    @Inject
    @Named( "defaultDatabaseFileStoreProvider" )
    private IFileStoreServiceProvider _defaultStore;

    @Inject
    private FileImagePublicService _service;

    private static final byte [ ] PNG = new byte [ ] {
            (byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10
    };

    @Test
    public void testFileOfTheDefaultStoreNotServed( ) throws Exception
    {
        // an attachment of the default store whose name has an image extension (a form response attachment)
        File file = new File( );
        file.setTitle( "attachment.png" );
        file.setMimeType( "image/png" );
        file.setSize( PNG.length );
        PhysicalFile physicalFile = new PhysicalFile( );
        physicalFile.setValue( PNG );
        file.setPhysicalFile( physicalFile );
        String strKey = _defaultStore.storeFile( file );
        try
        {
            assertNull( _service.getImageResource( Integer.parseInt( strKey ) ), "a file of the default store is not a public image" );
        }
        finally
        {
            _defaultStore.delete( strKey );
        }
    }

    @Test
    public void testImageStoredThroughTheServiceServed( ) throws Exception
    {
        java.io.File tmp = java.io.File.createTempFile( "public", ".png" );
        java.nio.file.Files.write( tmp.toPath( ), PNG );
        String strKey = _service.addImageResource( new MockMultipartItem( tmp, "illustration_image", "image/png", "illustration.png" ) );
        try
        {
            assertNotNull( (Object) strKey, "stored" );
            File stored = fr.paris.lutece.portal.business.file.FileHome.findByPrimaryKey( Integer.parseInt( strKey ) );
            assertEquals( "publicImageFileStoreProvider", stored.getOrigin( ), "origin of a public image" );
            assertEquals( "illustration.png", stored.getTitle( ), "title" );
            assertNotNull( _service.getImageResource( Integer.parseInt( strKey ) ), "an image stored through the service is served" );
        }
        finally
        {
            if ( strKey != null )
            {
                fr.paris.lutece.portal.business.file.FileHome.remove( Integer.parseInt( strKey ) );
            }
            tmp.delete( );
        }
    }
}
