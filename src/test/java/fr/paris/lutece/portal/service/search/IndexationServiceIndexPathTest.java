/*
 * Copyright (c) 2002-2026, City of Paris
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
package fr.paris.lutece.portal.service.search;

import java.io.File;
import java.nio.file.Path;

import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The tests use the Lucene index of their own build, under target/, and never the index of the temporary directory of
 * the machine (java.io.tmpdir/index of search.properties), which is shared by every build and every running JVM
 */
public class IndexationServiceIndexPathTest extends LuteceTestCase
{
    /**
     * The test value of microprofile-config.properties wins over search.properties
     */
    @Test
    public void testTestIndexPathWinsOverSearchProperties( )
    {
        assertEquals( "target/lucene-index", AppPropertiesService.getProperty( IndexationService.PATH_INDEX ) );
    }

    /**
     * The index directory of IndexationService is under target/ and not in the temporary directory of the machine
     *
     * @throws Exception
     *             if the directory cannot be opened
     */
    @Test
    public void testIndexDirectoryIsUnderTarget( ) throws Exception
    {
        Path target = new File( "target" ).getAbsoluteFile( ).toPath( ).normalize( );
        Path tmpIndex = new File( System.getProperty( "java.io.tmpdir" ), "index" ).getAbsoluteFile( ).toPath( ).normalize( );

        try ( Directory dir = IndexationService.getDirectoryIndex( ) )
        {
            assertTrue( "The index directory should be a file system directory", dir instanceof FSDirectory );
            Path index = ( (FSDirectory) dir ).getDirectory( ).toAbsolutePath( ).normalize( );
            assertTrue( "The index " + index + " should be under " + target, index.startsWith( target ) );
            assertFalse( "The index must not be the shared " + tmpIndex, index.startsWith( tmpIndex ) );
        }
    }
}
