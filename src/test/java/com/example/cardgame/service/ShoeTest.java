package com.example.cardgame.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShoeTest {
    private final Fakes fakes = new Fakes();

    @Test
    void shuffleReplacesTheOrderWithAShuffleOfTheUndealtCards() {
        List<Long> undealt = LongStream.rangeClosed(1, 52).boxed().toList();
        when(fakes.cards.undealtIds(1)).thenReturn(undealt);

        fakes.shoe.shuffle(fakes.daos(), 1);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> order = ArgumentCaptor.forClass(List.class);
        verify(fakes.shoeOrder).replace(eq(1L), order.capture());
        assertThat(order.getValue()).containsExactlyInAnyOrderElementsOf(undealt).isNotEqualTo(undealt);
    }
}
