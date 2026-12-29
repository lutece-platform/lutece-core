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
package fr.paris.lutece.portal.service.search;

import java.io.IOException;
import java.util.List;

import org.apache.lucene.document.Document;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.indexeraction.IndexerAction;
import fr.paris.lutece.portal.business.indexeraction.IndexerActionHome;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * A full indexing only removes the actions it has done
 */
public class IndexationServiceActionsTest extends LuteceTestCase
{
    private static final String NAME = "IndexationServiceActionsTest";

    /** Receives a change while it runs, and may fail */
    private static class ChangingIndexer implements SearchIndexer
    {
        private boolean _bFail;

        @Override
        public void indexDocuments( ) throws IOException
        {
            create( "during" );
            if ( _bFail )
            {
                throw new IOException( "test" );
            }
        }

        @Override
        public List<Document> getDocuments( String strIdDocument )
        {
            return List.of( );
        }

        @Override
        public String getName( )
        {
            return NAME;
        }

        @Override
        public String getVersion( )
        {
            return "1";
        }

        @Override
        public String getDescription( )
        {
            return NAME;
        }

        @Override
        public boolean isEnable( )
        {
            return true;
        }

        @Override
        public List<String> getListType( )
        {
            return List.of( );
        }

        @Override
        public String getSpecificSearchAppUrl( )
        {
            return "";
        }
    }

    private static void create( String strIdDocument )
    {
        IndexationService.addIndexerAction( strIdDocument, NAME, IndexerAction.TASK_MODIFY );
    }

    private static List<String> pending( )
    {
        return IndexerActionHome.getList( ).stream( ).filter( action -> NAME.equals( action.getIndexerName( ) ) ).map( IndexerAction::getIdDocument ).sorted( )
                .toList( );
    }

    @Test
    public void testActionsKeptByAFullIndexing( )
    {
        ChangingIndexer indexer = new ChangingIndexer( );
        IndexationService.registerIndexer( indexer );
        try
        {
            create( "before" );
            IndexationService.processIndexing( true );
            assertEquals( List.of( "during" ), pending( ) );

            IndexationService.processIndexing( true );
            indexer._bFail = true;
            create( "before" );
            IndexationService.processIndexing( true );
            assertTrue( pending( ).contains( "before" ) );
        }
        finally
        {
            IndexationService.unregisterIndexer( indexer );
            IndexerActionHome.getList( ).stream( ).filter( action -> NAME.equals( action.getIndexerName( ) ) )
                    .forEach( action -> IndexationService.removeIndexerAction( action.getIdAction( ) ) );
        }
    }
}
