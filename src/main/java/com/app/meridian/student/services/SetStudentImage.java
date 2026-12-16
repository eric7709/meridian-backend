package com.app.meridian.student.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.media.ImageUrlPolicy;
import com.app.meridian.media.services.SetUserImage;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Sets or removes a student's photo from a link the frontend already uploaded. */
@Service
@RequiredArgsConstructor
public class SetStudentImage {

    private final StudentRepository studentRepository;
    private final SetUserImage setUserImage;
    private final ImageUrlPolicy imageUrlPolicy;

    @Transactional
    public Student set(Long studentId, String imageUrl) {
        ValidationUtils.requireNonNull(studentId, "Student ID");
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new NotFoundException("Student not found"));
        setUserImage.apply(student.getUser().getId(), imageUrlPolicy.clean(imageUrl));
        return student;
    }
}
